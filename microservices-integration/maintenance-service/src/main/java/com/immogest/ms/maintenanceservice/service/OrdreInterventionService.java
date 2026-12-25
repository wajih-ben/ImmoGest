package com.immogest.ms.maintenanceservice.service;

import com.immogest.ms.maintenanceservice.dto.*;
import com.immogest.ms.maintenanceservice.entity.Devis;
import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.event.MaintenanceEventPublisher;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.exception.ResourceNotFoundException;
import com.immogest.ms.maintenanceservice.repository.DevisRepository;
import com.immogest.ms.maintenanceservice.repository.OrdreInterventionRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrdreInterventionService {

    private static final BigDecimal SEUIL_DEVIS_ELEVE = new BigDecimal("5000.00");

    private final OrdreInterventionRepository ordreRepository;
    private final DevisRepository devisRepository;
    private final PrestataireRepository prestataireRepository;
    private final MaintenanceEventPublisher eventPublisher;

    public OrdreInterventionService(
        OrdreInterventionRepository ordreRepository,
        DevisRepository devisRepository,
        PrestataireRepository prestataireRepository,
        MaintenanceEventPublisher eventPublisher
    ) {
        this.ordreRepository = ordreRepository;
        this.devisRepository = devisRepository;
        this.prestataireRepository = prestataireRepository;
        this.eventPublisher = eventPublisher;
    }

    public OrdreInterventionDto createOrdre(OrdreInterventionRequest request) {
        OrdreIntervention ordre = new OrdreIntervention();
        ordre.setBienId(request.bienId());
        ordre.setIncidentId(request.incidentId());
        ordre.setTitre(request.titre().trim());
        ordre.setDescription(request.description() == null ? null : request.description().trim());
        ordre.setStatut("CREE");

        if (request.prestataireId() != null) {
            Prestataire p = findActivePrestataire(request.prestataireId());
            ordre.setPrestataire(p);
        }

        return OrdreInterventionDto.from(ordreRepository.save(ordre));
    }

    @Transactional(readOnly = true)
    public Page<OrdreInterventionDto> listOrdres(Long bienId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "dateCreation"));
        if (bienId != null) {
            return ordreRepository.findByBienIdOrderByDateCreationDesc(bienId, pageable)
                .map(OrdreInterventionDto::from);
        }
        return ordreRepository.findAll(pageable).map(OrdreInterventionDto::from);
    }

    @Transactional(readOnly = true)
    public OrdreInterventionDto getOrdre(Long id) {
        return OrdreInterventionDto.from(findOrdre(id));
    }

    public DevisDto soumettreDevis(Long ordreId, DevisRequest request) {
        OrdreIntervention ordre = findOrdre(ordreId);
        if ("TERMINE".equals(ordre.getStatut())) {
            throw new BusinessException("Impossible de soumettre un devis sur une intervention déjà terminée.");
        }
        if (request.montant() == null || request.montant().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant du devis doit être strictement positif.");
        }

        Prestataire prestataire = findActivePrestataire(request.prestataireId());

        Devis devis = new Devis();
        devis.setOrdreIntervention(ordre);
        devis.setPrestataire(prestataire);
        devis.setMontant(request.montant());
        devis.setEstConcurrent(Boolean.TRUE.equals(request.estConcurrent()));
        devis.setValideProprietaire(false);
        devis.setStatut("SOUMIS");

        boolean isEleve = request.montant().compareTo(SEUIL_DEVIS_ELEVE) > 0;
        ordre.setStatut(isEleve ? "ATTENTE_ACCORD_PROPRIO" : "ATTENTE_DEVIS");
        ordreRepository.save(ordre);

        Devis saved = devisRepository.save(devis);
        if (isEleve && eventPublisher != null) {
            eventPublisher.publishDevisEleveSoumis(
                saved.getId(), ordre.getId(), ordre.getBienId(), saved.getMontant()
            );
        }
        return DevisDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<DevisDto> listDevis(Long ordreId) {
        findOrdre(ordreId);
        return devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(ordreId)
            .stream()
            .map(DevisDto::from)
            .toList();
    }

    public DevisDto validerDevis(Long devisId, boolean parProprietaire) {
        Devis devis = findDevis(devisId);
        if (!"SOUMIS".equals(devis.getStatut())) {
            throw new BusinessException("Seul un devis en statut SOUMIS peut être validé.");
        }
        OrdreIntervention ordre = devis.getOrdreIntervention();
        if ("TERMINE".equals(ordre.getStatut())) {
            throw new BusinessException("L'intervention est déjà terminée.");
        }

        List<Devis> tousDevis = devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(ordre.getId());
        if (devis.getMontant().compareTo(SEUIL_DEVIS_ELEVE) > 0) {
            if (!parProprietaire) {
                throw new BusinessException("RM-04 : Un devis supérieur à 5000 MAD exige l'accord du propriétaire.");
            }
            boolean hasConcurrent = tousDevis.stream()
                .anyMatch(d -> Boolean.TRUE.equals(d.getEstConcurrent())
                    || (!d.getId().equals(devisId) && !d.getPrestataire().getId().equals(devis.getPrestataire().getId())));
            if (!hasConcurrent) {
                throw new BusinessException("RM-04 : Un devis supérieur à 5000 MAD exige au moins un devis concurrent avant validation.");
            }
        }

        devis.setStatut("ACCEPTE");
        if (parProprietaire) {
            devis.setValideProprietaire(true);
        }
        Devis saved = devisRepository.save(devis);

        // Refuser les autres devis encore SOUMIS sur le même ordre
        for (Devis autre : tousDevis) {
            if (!autre.getId().equals(devisId) && "SOUMIS".equals(autre.getStatut())) {
                autre.setStatut("REFUSE");
                devisRepository.save(autre);
            }
        }

        ordre.setPrestataire(devis.getPrestataire());
        ordre.setStatut("EN_COURS");
        ordreRepository.save(ordre);

        return DevisDto.from(saved);
    }

    public DevisDto refuserDevis(Long devisId) {
        Devis devis = findDevis(devisId);
        if (!"SOUMIS".equals(devis.getStatut())) {
            throw new BusinessException("Seul un devis en statut SOUMIS peut être refusé.");
        }
        devis.setStatut("REFUSE");
        OrdreIntervention ordre = devis.getOrdreIntervention();
        ordre.setStatut("ATTENTE_DEVIS");
        ordreRepository.save(ordre);
        return DevisDto.from(devisRepository.save(devis));
    }

    public OrdreInterventionDto cloturer(Long ordreId, ClotureInterventionRequest request) {
        OrdreIntervention ordre = findOrdre(ordreId);
        if ("TERMINE".equals(ordre.getStatut())) {
            throw new BusinessException("Cette intervention est déjà terminée.");
        }
        if (request.coutFinal() == null || request.coutFinal().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Le coût final ne peut pas être négatif.");
        }
        ordre.setCoutFinal(request.coutFinal());
        ordre.setDateCloture(LocalDateTime.now());
        ordre.setStatut("TERMINE");
        return OrdreInterventionDto.from(ordreRepository.save(ordre));
    }

    @Transactional(readOnly = true)
    public HistoriqueCoutsBienDto getHistoriqueEtCouts(Long bienId, LocalDate dateDebut, LocalDate dateFin) {
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new BusinessException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        List<OrdreIntervention> ordres;
        if (dateDebut != null || dateFin != null) {
            LocalDateTime start = (dateDebut != null ? dateDebut : LocalDate.of(2000, 1, 1)).atStartOfDay();
            LocalDateTime end = (dateFin != null ? dateFin : LocalDate.of(2100, 12, 31)).atTime(LocalTime.MAX);
            ordres = ordreRepository.findByBienIdAndDateCreationBetweenOrderByDateCreationDesc(bienId, start, end);
        } else {
            ordres = ordreRepository.findByBienIdOrderByDateCreationDesc(bienId);
        }

        long terminees = ordres.stream().filter(o -> "TERMINE".equals(o.getStatut())).count();
        BigDecimal coutTotal = ordres.stream()
            .filter(o -> "TERMINE".equals(o.getStatut()) && o.getCoutFinal() != null)
            .map(OrdreIntervention::getCoutFinal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<OrdreInterventionDto> dtos = ordres.stream().map(OrdreInterventionDto::from).toList();
        return new HistoriqueCoutsBienDto(bienId, ordres.size(), terminees, coutTotal, dtos);
    }

    private OrdreIntervention findOrdre(Long id) {
        return ordreRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Ordre d'intervention introuvable : " + id));
    }

    private Devis findDevis(Long id) {
        return devisRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Devis introuvable : " + id));
    }

    private Prestataire findActivePrestataire(Long id) {
        Prestataire p = prestataireRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Prestataire introuvable : " + id));
        if (!Boolean.TRUE.equals(p.getActif())) {
            throw new BusinessException("Le prestataire est désactivé.");
        }
        return p;
    }
}
