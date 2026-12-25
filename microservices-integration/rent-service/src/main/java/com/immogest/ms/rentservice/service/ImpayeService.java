package com.immogest.ms.rentservice.service;

import com.immogest.ms.rentservice.dto.DossierImpayeDto;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.entity.DossierImpaye;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.ResourceNotFoundException;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import com.immogest.ms.rentservice.repository.DossierImpayeRepository;
import com.immogest.ms.rentservice.repository.PaiementRepository;
import com.immogest.ms.rentservice.soap.GarantieDecision;
import com.immogest.ms.rentservice.soap.GarantieSoapClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ImpayeService {

    private final AppelLoyerRepository appelLoyerRepository;
    private final PaiementRepository paiementRepository;
    private final DossierImpayeRepository dossierImpayeRepository;
    private final GarantieSoapClient garantieSoapClient;
    private final RentEventPublisher eventPublisher;

    public ImpayeService(
        AppelLoyerRepository appelLoyerRepository,
        PaiementRepository paiementRepository,
        DossierImpayeRepository dossierImpayeRepository,
        GarantieSoapClient garantieSoapClient,
        RentEventPublisher eventPublisher
    ) {
        this.appelLoyerRepository = appelLoyerRepository;
        this.paiementRepository = paiementRepository;
        this.dossierImpayeRepository = dossierImpayeRepository;
        this.garantieSoapClient = garantieSoapClient;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Detecte les appels en retard, ouvre les dossiers impayes, applique RM-06 et declare au SOAP RM-03.
     */
    public List<DossierImpayeDto> detecterImpayes(LocalDate dateReference) {
        LocalDate ref = dateReference != null ? dateReference : LocalDate.now();
        List<AppelLoyer> enRetard = appelLoyerRepository.findByStatutInAndDateEcheanceBefore(
            List.of("EMIS", "PARTIEL"),
            ref
        );

        List<DossierImpayeDto> created = new ArrayList<>();
        for (AppelLoyer appel : enRetard) {
            appel.setStatut("IMPAYE");
            appelLoyerRepository.save(appel);

            DossierImpaye dossier = dossierImpayeRepository.findByAppelLoyerId(appel.getId()).orElse(null);
            if (dossier != null) {
                created.add(DossierImpayeDto.fromEntity(dossier));
                continue;
            }

            long nbImpayesBail = dossierImpayeRepository.countByBailId(appel.getBailId()) + 1;
            boolean recouvrement = nbImpayesBail > 2;

            dossier = new DossierImpaye();
            dossier.setAppelLoyerId(appel.getId());
            dossier.setBailId(appel.getBailId());
            dossier.setProcedureRecouvrement(recouvrement);

            if (recouvrement) {
                dossier.setStatutGarantie("RECOUVREMENT");
                dossier.setMontantCouvert(BigDecimal.ZERO);
            } else {
                BigDecimal montantDu = computeResteAPayer(appel);
                GarantieDecision decision = garantieSoapClient.declareImpaye(appel.getBailId(), appel.getId(), montantDu);
                dossier.setNbTentativesSoap(1);
                dossier.setStatutGarantie(decision.statutGarantie());
                dossier.setMontantCouvert(decision.montantCouvert() != null ? decision.montantCouvert() : BigDecimal.ZERO);
                dossier.setPlafondAnnuelRestant(decision.plafondAnnuelRestant());
            }

            DossierImpaye saved = dossierImpayeRepository.save(dossier);
            eventPublisher.publishLoyerImpayeDetecte(
                saved.getId(),
                saved.getAppelLoyerId(),
                saved.getBailId(),
                saved.getStatutGarantie(),
                saved.isProcedureRecouvrement()
            );
            created.add(DossierImpayeDto.fromEntity(saved));
        }
        return created;
    }

    /**
     * Re-tente la declaration au service SOAP Garantie Loyers pour un dossier existant (RM-03).
     */
    public DossierImpayeDto declarerGarantieSoap(Long dossierImpayeId) {
        DossierImpaye dossier = dossierImpayeRepository.findById(dossierImpayeId)
            .orElseThrow(() -> new ResourceNotFoundException("DossierImpaye introuvable : " + dossierImpayeId));

        AppelLoyer appel = appelLoyerRepository.findById(dossier.getAppelLoyerId())
            .orElseThrow(() -> new ResourceNotFoundException("AppelLoyer introuvable : " + dossier.getAppelLoyerId()));

        BigDecimal montantDu = computeResteAPayer(appel);
        GarantieDecision decision = garantieSoapClient.declareImpaye(dossier.getBailId(), appel.getId(), montantDu);

        dossier.setNbTentativesSoap((dossier.getNbTentativesSoap() != null ? dossier.getNbTentativesSoap() : 0) + 1);
        if (!dossier.isProcedureRecouvrement()) {
            dossier.setStatutGarantie(decision.statutGarantie());
        }
        dossier.setMontantCouvert(decision.montantCouvert() != null ? decision.montantCouvert() : BigDecimal.ZERO);
        dossier.setPlafondAnnuelRestant(decision.plafondAnnuelRestant());

        return DossierImpayeDto.fromEntity(dossierImpayeRepository.save(dossier));
    }

    @Transactional(readOnly = true)
    public List<DossierImpayeDto> listImpayesByBail(Long bailId) {
        return dossierImpayeRepository.findByBailIdOrderByDateMajDesc(bailId)
            .stream()
            .map(DossierImpayeDto::fromEntity)
            .toList();
    }

    private BigDecimal computeResteAPayer(AppelLoyer appel) {
        BigDecimal dejaPaye = paiementRepository.sumMontantByAppelLoyerId(appel.getId());
        if (dejaPaye == null) {
            dejaPaye = BigDecimal.ZERO;
        }
        return appel.getMontantTotal().subtract(dejaPaye).max(BigDecimal.ZERO);
    }
}
