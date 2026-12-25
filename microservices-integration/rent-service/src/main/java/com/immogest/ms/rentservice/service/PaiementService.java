package com.immogest.ms.rentservice.service;

import com.immogest.ms.rentservice.dto.PaiementDto;
import com.immogest.ms.rentservice.dto.PaiementRequest;
import com.immogest.ms.rentservice.dto.SoldeAppelDto;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.entity.Paiement;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.exception.ResourceNotFoundException;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import com.immogest.ms.rentservice.repository.PaiementRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PaiementService {

    private static final Set<String> MODES_VALIDES = Set.of("ESPECES", "CARTE", "VIREMENT");

    private final AppelLoyerRepository appelLoyerRepository;
    private final PaiementRepository paiementRepository;
    private final RentEventPublisher eventPublisher;

    public PaiementService(
        AppelLoyerRepository appelLoyerRepository,
        PaiementRepository paiementRepository,
        RentEventPublisher eventPublisher
    ) {
        this.appelLoyerRepository = appelLoyerRepository;
        this.paiementRepository = paiementRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Enregistre un paiement, recalcule le solde et met a jour le statut de l'appel (F-23).
     */
    public PaiementDto enregistrerPaiement(PaiementRequest request) {
        if (request.montant() == null || request.montant().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant du paiement doit etre strictement positif");
        }
        String mode = request.modePaiement().trim().toUpperCase();
        if (!MODES_VALIDES.contains(mode)) {
            throw new BusinessException("Mode de paiement invalide : " + request.modePaiement());
        }

        AppelLoyer appel = appelLoyerRepository.findById(request.appelLoyerId())
            .orElseThrow(() -> new ResourceNotFoundException("AppelLoyer introuvable : " + request.appelLoyerId()));

        if ("PAYE".equals(appel.getStatut())) {
            throw new BusinessException("Cet appel de loyer est deja entierement PAYE");
        }

        BigDecimal dejaPaye = paiementRepository.sumMontantByAppelLoyerId(appel.getId());
        if (dejaPaye == null) {
            dejaPaye = BigDecimal.ZERO;
        }
        BigDecimal nouveauTotalPaye = dejaPaye.add(request.montant());
        if (nouveauTotalPaye.compareTo(appel.getMontantTotal()) > 0) {
            throw new BusinessException("Le paiement depasse le reste a payer de l'appel de loyer");
        }

        boolean soldeTotal = nouveauTotalPaye.compareTo(appel.getMontantTotal()) == 0;
        String nouveauStatut = soldeTotal ? "PAYE" : "PARTIEL";
        String refQuittance = soldeTotal
            ? "quittances/bail-" + appel.getBailId() + "-" + appel.getAnnee() + "-" + String.format("%02d", appel.getMois()) + ".pdf"
            : null;

        Paiement paiement = new Paiement();
        paiement.setAppelLoyerId(appel.getId());
        paiement.setMontant(request.montant());
        paiement.setModePaiement(mode);
        paiement.setRefTransaction(request.refTransaction());
        paiement.setRefQuittancePdf(refQuittance);

        Paiement saved = paiementRepository.save(paiement);
        appel.setStatut(nouveauStatut);
        appelLoyerRepository.save(appel);

        eventPublisher.publishPaiementRecu(
            saved.getId(),
            appel.getId(),
            appel.getBailId(),
            saved.getMontant(),
            nouveauStatut,
            refQuittance
        );

        return PaiementDto.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public SoldeAppelDto getSoldeAppel(Long appelLoyerId) {
        AppelLoyer appel = appelLoyerRepository.findById(appelLoyerId)
            .orElseThrow(() -> new ResourceNotFoundException("AppelLoyer introuvable : " + appelLoyerId));

        BigDecimal totalPaye = paiementRepository.sumMontantByAppelLoyerId(appelLoyerId);
        if (totalPaye == null) {
            totalPaye = BigDecimal.ZERO;
        }
        BigDecimal reste = appel.getMontantTotal().subtract(totalPaye).max(BigDecimal.ZERO);
        List<PaiementDto> paiements = paiementRepository.findByAppelLoyerIdOrderByDatePaiementDesc(appelLoyerId)
            .stream()
            .map(PaiementDto::fromEntity)
            .toList();

        return new SoldeAppelDto(
            appel.getId(),
            appel.getBailId(),
            appel.getMontantTotal(),
            totalPaye,
            reste,
            appel.getStatut(),
            paiements
        );
    }
}
