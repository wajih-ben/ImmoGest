package com.immogest.ms.maintenanceservice.service;

import com.immogest.ms.maintenanceservice.dto.ContratEntretienDto;
import com.immogest.ms.maintenanceservice.dto.ContratEntretienRequest;
import com.immogest.ms.maintenanceservice.entity.ContratEntretien;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.exception.ResourceNotFoundException;
import com.immogest.ms.maintenanceservice.repository.ContratEntretienRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContratEntretienService {

    private final ContratEntretienRepository contratRepository;
    private final PrestataireRepository prestataireRepository;

    public ContratEntretienService(
        ContratEntretienRepository contratRepository,
        PrestataireRepository prestataireRepository
    ) {
        this.contratRepository = contratRepository;
        this.prestataireRepository = prestataireRepository;
    }

    public ContratEntretienDto create(ContratEntretienRequest request) {
        if (request.dateFin().isBefore(request.dateDebut())) {
            throw new BusinessException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        if (request.montantAnnuel() == null || request.montantAnnuel().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant annuel doit être strictement positif.");
        }
        String reference = request.reference().trim();
        if (contratRepository.existsByReference(reference)) {
            throw new BusinessException("Un contrat avec la référence '" + reference + "' existe déjà.");
        }

        Prestataire prestataire = prestataireRepository.findById(request.prestataireId())
            .orElseThrow(() -> new ResourceNotFoundException("Prestataire introuvable : " + request.prestataireId()));
        if (!Boolean.TRUE.equals(prestataire.getActif())) {
            throw new BusinessException("Impossible de créer un contrat pour un prestataire désactivé.");
        }

        ContratEntretien contrat = new ContratEntretien();
        contrat.setPrestataire(prestataire);
        contrat.setBienId(request.bienId());
        contrat.setReference(reference);
        contrat.setDateDebut(request.dateDebut());
        contrat.setDateFin(request.dateFin());
        contrat.setMontantAnnuel(request.montantAnnuel());
        contrat.setStatut(request.dateFin().isBefore(LocalDate.now()) ? "EXPIRE" : "ACTIF");

        return ContratEntretienDto.from(contratRepository.save(contrat));
    }

    @Transactional(readOnly = true)
    public List<ContratEntretienDto> list(Long bienId, Long prestataireId) {
        List<ContratEntretien> list;
        if (bienId != null) {
            list = contratRepository.findByBienIdOrderByDateDebutDesc(bienId);
        } else if (prestataireId != null) {
            list = contratRepository.findByPrestataireIdOrderByDateDebutDesc(prestataireId);
        } else {
            list = contratRepository.findAll();
        }
        return list.stream().map(ContratEntretienDto::from).toList();
    }

    public ContratEntretienDto resilier(Long id) {
        ContratEntretien contrat = contratRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Contrat d'entretien introuvable : " + id));
        if ("RESILIE".equals(contrat.getStatut())) {
            throw new BusinessException("Ce contrat est déjà résilié.");
        }
        contrat.setStatut("RESILIE");
        return ContratEntretienDto.from(contratRepository.save(contrat));
    }
}
