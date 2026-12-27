package com.immogest.ms.rentservice.service;

import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import com.immogest.ms.rentservice.dto.AppelLoyerRequest;
import com.immogest.ms.rentservice.dto.CreateScheduleRequest;
import com.immogest.ms.rentservice.dto.ScheduleCreatedDto;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AppelLoyerService {

    private final AppelLoyerRepository appelLoyerRepository;
    private final RentEventPublisher eventPublisher;
    private final Set<Long> bauxResilies = ConcurrentHashMap.newKeySet();

    public AppelLoyerService(
        AppelLoyerRepository appelLoyerRepository,
        RentEventPublisher eventPublisher
    ) {
        this.appelLoyerRepository = appelLoyerRepository;
        this.eventPublisher = eventPublisher;
    }

    public void markBailTermine(Long bailId) {
        if (bailId != null) {
            bauxResilies.add(bailId);
        }
    }

    /**
     * Cree l'echeancier mensuel complet d'un bail de maniere idempotente (F-22).
     */
    public ScheduleCreatedDto createSchedule(CreateScheduleRequest request) {
        if (request.dateFin().isBefore(request.dateDebut())) {
            throw new BusinessException("dateFin doit etre posterieure ou egale a dateDebut");
        }
        validateAmounts(request.loyerMensuel(), request.chargesMensuelles());

        BigDecimal charges = request.chargesMensuelles() != null ? request.chargesMensuelles() : BigDecimal.ZERO;
        YearMonth start = YearMonth.from(request.dateDebut());
        YearMonth end = YearMonth.from(request.dateFin());

        List<AppelLoyerDto> result = new ArrayList<>();
        int createdCount = 0;
        int existingCount = 0;

        YearMonth current = start;
        while (!current.isAfter(end)) {
            Optional<AppelLoyer> existing = appelLoyerRepository.findByBailIdAndMoisAndAnnee(
                request.bailId(),
                current.getMonthValue(),
                current.getYear()
            );
            if (existing.isPresent()) {
                existingCount++;
                result.add(AppelLoyerDto.fromEntity(existing.get()));
            } else {
                AppelLoyer appel = buildAppel(
                    request.bailId(),
                    request.locataireId(),
                    current.getMonthValue(),
                    current.getYear(),
                    request.loyerMensuel(),
                    charges,
                    LocalDate.of(current.getYear(), current.getMonthValue(), Math.min(5, current.lengthOfMonth()))
                );
                AppelLoyer saved = appelLoyerRepository.save(appel);
                createdCount++;
                result.add(AppelLoyerDto.fromEntity(saved));
                eventPublisher.publishAppelLoyerEmis(
                    saved.getId(),
                    saved.getBailId(),
                    saved.getLocataireId(),
                    saved.getMois(),
                    saved.getAnnee(),
                    saved.getMontantTotal()
                );
            }
            current = current.plusMonths(1);
        }

        boolean alreadyExisted = createdCount == 0 && existingCount > 0;
        return new ScheduleCreatedDto(
            request.bailId(),
            result.size(),
            createdCount,
            existingCount,
            alreadyExisted,
            result
        );
    }

    /**
     * Emet un appel de loyer pour un mois donne de maniere idempotente.
     */
    public EmittedAppelResult emettreAppel(AppelLoyerRequest request) {
        validateAmounts(request.montantLoyer(), request.montantCharges());

        Optional<AppelLoyer> existing = appelLoyerRepository.findByBailIdAndMoisAndAnnee(
            request.bailId(),
            request.mois(),
            request.annee()
        );
        if (existing.isPresent()) {
            return new EmittedAppelResult(AppelLoyerDto.fromEntity(existing.get()), false);
        }

        BigDecimal charges = request.montantCharges() != null ? request.montantCharges() : BigDecimal.ZERO;
        YearMonth ym = YearMonth.of(request.annee(), request.mois());
        LocalDate echeance = request.dateEcheance() != null
            ? request.dateEcheance()
            : LocalDate.of(request.annee(), request.mois(), Math.min(5, ym.lengthOfMonth()));

        AppelLoyer saved = appelLoyerRepository.save(buildAppel(
            request.bailId(),
            request.locataireId(),
            request.mois(),
            request.annee(),
            request.montantLoyer(),
            charges,
            echeance
        ));

        eventPublisher.publishAppelLoyerEmis(
            saved.getId(),
            saved.getBailId(),
            saved.getLocataireId(),
            saved.getMois(),
            saved.getAnnee(),
            saved.getMontantTotal()
        );
        return new EmittedAppelResult(AppelLoyerDto.fromEntity(saved), true);
    }

    /**
     * Job mensuel automatique (1er du mois a 01:00) pour emettre les appels manquants des baux suivis.
     */
    @Scheduled(cron = "0 0 1 1 * *")
    public int genererAppelsMensuels() {
        LocalDate now = LocalDate.now();
        int mois = now.getMonthValue();
        int annee = now.getYear();

        Map<Long, AppelLoyer> latestByBail = new HashMap<>();
        for (AppelLoyer appel : appelLoyerRepository.findAll()) {
            latestByBail.putIfAbsent(appel.getBailId(), appel);
        }

        int created = 0;
        for (AppelLoyer template : latestByBail.values()) {
            if (bauxResilies.contains(template.getBailId()) || "RESILIE".equalsIgnoreCase(template.getStatut())) {
                continue;
            }
            if (!appelLoyerRepository.existsByBailIdAndMoisAndAnnee(template.getBailId(), mois, annee)) {
                AppelLoyer saved = appelLoyerRepository.save(buildAppel(
                    template.getBailId(),
                    template.getLocataireId(),
                    mois,
                    annee,
                    template.getMontantLoyer(),
                    template.getMontantCharges(),
                    LocalDate.of(annee, mois, 5)
                ));
                created++;
                eventPublisher.publishAppelLoyerEmis(
                    saved.getId(),
                    saved.getBailId(),
                    saved.getLocataireId(),
                    saved.getMois(),
                    saved.getAnnee(),
                    saved.getMontantTotal()
                );
            }
        }
        return created;
    }

    @Transactional(readOnly = true)
    public Page<AppelLoyerDto> listLoyers(Long bailId, Pageable pageable) {
        if (bailId == null) {
            return appelLoyerRepository.findAllByOrderByAnneeDescMoisDesc(pageable)
                .map(AppelLoyerDto::fromEntity);
        }
        return appelLoyerRepository.findByBailIdOrderByAnneeDescMoisDesc(bailId, pageable)
            .map(AppelLoyerDto::fromEntity);
    }

    private void validateAmounts(BigDecimal loyer, BigDecimal charges) {
        if (loyer == null || loyer.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant du loyer doit etre strictement positif");
        }
        if (charges != null && charges.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Le montant des charges ne peut pas etre negatif");
        }
    }

    private AppelLoyer buildAppel(
        Long bailId,
        Long locataireId,
        int mois,
        int annee,
        BigDecimal loyer,
        BigDecimal charges,
        LocalDate echeance
    ) {
        AppelLoyer appel = new AppelLoyer();
        appel.setBailId(bailId);
        appel.setLocataireId(locataireId);
        appel.setMois(mois);
        appel.setAnnee(annee);
        appel.setMontantLoyer(loyer);
        appel.setMontantCharges(charges);
        appel.setMontantTotal(loyer.add(charges));
        appel.setDateEcheance(echeance);
        appel.setStatut("EMIS");
        return appel;
    }

    public record EmittedAppelResult(AppelLoyerDto dto, boolean created) {
    }
}
