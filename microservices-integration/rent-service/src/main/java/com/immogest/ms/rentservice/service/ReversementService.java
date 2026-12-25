package com.immogest.ms.rentservice.service;

import com.immogest.ms.rentservice.dto.ReversementDto;
import com.immogest.ms.rentservice.dto.ReversementRequest;
import com.immogest.ms.rentservice.entity.ReversementProprietaire;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.exception.ResourceNotFoundException;
import com.immogest.ms.rentservice.repository.ReversementProprietaireRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReversementService {

    private static final BigDecimal TAUX_DEFAUT = new BigDecimal("8.00");
    private static final BigDecimal CENT = new BigDecimal("100");

    private final ReversementProprietaireRepository reversementRepository;
    private final RentEventPublisher eventPublisher;

    public ReversementService(
        ReversementProprietaireRepository reversementRepository,
        RentEventPublisher eventPublisher
    ) {
        this.reversementRepository = reversementRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Prepare un reversement mensuel proprietaire avec calcul des honoraires agence (F-24).
     */
    public PreparedReversementResult preparerReversement(ReversementRequest request) {
        if (request.montantBrut() == null || request.montantBrut().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant brut du reversement doit etre strictement positif");
        }
        BigDecimal taux = request.tauxHonoraires() != null ? request.tauxHonoraires() : TAUX_DEFAUT;
        if (taux.compareTo(BigDecimal.ZERO) < 0 || taux.compareTo(CENT) > 0) {
            throw new BusinessException("Le taux d'honoraires doit etre compris entre 0 et 100");
        }

        Optional<ReversementProprietaire> existing = reversementRepository
            .findByProprietaireIdAndBienIdAndMoisAndAnnee(
                request.proprietaireId(),
                request.bienId(),
                request.mois(),
                request.annee()
            );
        if (existing.isPresent()) {
            return new PreparedReversementResult(ReversementDto.fromEntity(existing.get()), false);
        }

        BigDecimal honoraires = request.montantBrut()
            .multiply(taux)
            .divide(CENT, 2, RoundingMode.HALF_UP);
        BigDecimal montantNet = request.montantBrut().subtract(honoraires);

        ReversementProprietaire rev = new ReversementProprietaire();
        rev.setProprietaireId(request.proprietaireId());
        rev.setBienId(request.bienId());
        rev.setMois(request.mois());
        rev.setAnnee(request.annee());
        rev.setMontantBrut(request.montantBrut());
        rev.setHonorairesAgence(honoraires);
        rev.setMontantNet(montantNet);
        rev.setStatut("PREPARE");

        return new PreparedReversementResult(
            ReversementDto.fromEntity(reversementRepository.save(rev)),
            true
        );
    }

    /**
     * Valide le versement effectif au proprietaire et publie ReversementEffectue (F-24).
     */
    public ReversementDto verserReversement(Long reversementId) {
        ReversementProprietaire rev = reversementRepository.findById(reversementId)
            .orElseThrow(() -> new ResourceNotFoundException("Reversement introuvable : " + reversementId));

        if ("VERSE".equals(rev.getStatut())) {
            throw new BusinessException("Ce reversement a deja ete VERSE");
        }

        rev.setStatut("VERSE");
        rev.setDateReversement(LocalDate.now());
        ReversementProprietaire saved = reversementRepository.save(rev);

        eventPublisher.publishReversementEffectue(
            saved.getId(),
            saved.getProprietaireId(),
            saved.getBienId(),
            saved.getMois(),
            saved.getAnnee(),
            saved.getMontantNet()
        );
        return ReversementDto.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<ReversementDto> listByProprietaire(Long proprietaireId) {
        return reversementRepository.findByProprietaireIdOrderByAnneeDescMoisDesc(proprietaireId)
            .stream()
            .map(ReversementDto::fromEntity)
            .toList();
    }

    public record PreparedReversementResult(ReversementDto dto, boolean created) {
    }
}
