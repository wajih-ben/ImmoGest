package com.immogest.ms.incidentservice.service;

import com.immogest.ms.incidentservice.dto.*;
import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.event.IncidentEventPublisher;
import com.immogest.ms.incidentservice.exception.BusinessException;
import com.immogest.ms.incidentservice.exception.ResourceNotFoundException;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class IncidentService {

    private static final Set<String> CATEGORIES_GRAVES = Set.of("DEGAT_EAUX", "FUITE_GAZ", "PANNE_ELEC");

    private final IncidentRepository incidentRepository;
    private final HistoriqueIncidentRepository historiqueRepository;
    private final IncidentEventPublisher eventPublisher;

    public IncidentService(
        IncidentRepository incidentRepository,
        HistoriqueIncidentRepository historiqueRepository,
        IncidentEventPublisher eventPublisher
    ) {
        this.incidentRepository = incidentRepository;
        this.historiqueRepository = historiqueRepository;
        this.eventPublisher = eventPublisher;
    }

    public IncidentDto declarer(IncidentDeclareRequest request, String auteurId) {
        String cat = request.categorie().trim().toUpperCase();
        String gravite;
        if (request.gravite() != null && !request.gravite().isBlank()) {
            gravite = request.gravite().trim().toUpperCase();
        } else {
            gravite = CATEGORIES_GRAVES.contains(cat) ? "GRAVE" : "NORMALE";
        }

        Incident incident = new Incident();
        incident.setReference("INC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        incident.setBienId(request.bienId());
        incident.setBailId(request.bailId());
        incident.setLocataireId(request.locataireId());
        incident.setCategorie(cat);
        incident.setGravite(gravite);
        incident.setStatut("DECLARE");
        incident.setDescription(request.description().trim());
        incident.setAlerteGraveEnvoyee(false);

        Incident saved = incidentRepository.save(incident);
        saved = triggerGraveAlertIfNeeded(saved);

        HistoriqueIncident hist = new HistoriqueIncident();
        hist.setIncident(saved);
        hist.setAncienStatut(null);
        hist.setNouveauStatut("DECLARE");
        hist.setAuteurId(auteurId == null || auteurId.isBlank() ? "locataire-" + request.locataireId() : auteurId);
        hist.setCommentaire("Déclaration initiale de l'incident");
        historiqueRepository.save(hist);

        return IncidentDto.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<IncidentDto> list(Long bienId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "dateDeclaration"));
        if (bienId != null) {
            return incidentRepository.findByBienIdOrderByDateDeclarationDesc(bienId, pageable)
                .map(IncidentDto::from);
        }
        return incidentRepository.findAll(pageable).map(IncidentDto::from);
    }

    @Transactional(readOnly = true)
    public IncidentDto getById(Long id) {
        return IncidentDto.from(findIncident(id));
    }

    public IncidentDto qualifier(Long id, QualificationIncidentRequest request, String auteurId) {
        Incident incident = findIncident(id);
        requireStatut(incident, "DECLARE", "QUALIFIE");
        if (request != null && request.gravite() != null && !request.gravite().isBlank()) {
            incident.setGravite(request.gravite().trim().toUpperCase());
        }
        String comm = request != null ? request.commentaire() : null;
        IncidentDto dto = transition(incident, "QUALIFIE", auteurId, comm != null ? comm : "Incident qualifié");
        return IncidentDto.from(triggerGraveAlertIfNeeded(incident));
    }

    @Transactional(readOnly = true)
    public List<IncidentDto> listPrioritaires() {
        return incidentRepository.findActivePrioritaires()
            .stream()
            .map(IncidentDto::from)
            .toList();
    }

    private Incident triggerGraveAlertIfNeeded(Incident incident) {
        if ("GRAVE".equals(incident.getGravite()) && !Boolean.TRUE.equals(incident.getAlerteGraveEnvoyee())) {
            if (eventPublisher != null) {
                eventPublisher.publishIncidentGrave(
                    incident.getId(),
                    incident.getBienId(),
                    incident.getTechnicienId(),
                    incident.getCategorie(),
                    incident.getDateDeclaration()
                );
            }
            incident.setAlerteGraveEnvoyee(true);
            return incidentRepository.save(incident);
        }
        return incident;
    }

    public IncidentDto affecter(Long id, AffectationIncidentRequest request, String auteurId) {
        if (request == null || request.technicienId() == null) {
            throw new BusinessException("Un technicien doit être affecté à l'incident.");
        }
        Incident incident = findIncident(id);
        requireStatut(incident, "QUALIFIE", "AFFECTE");
        incident.setTechnicienId(request.technicienId());
        return transition(
            incident,
            "AFFECTE",
            auteurId,
            request.commentaire() != null ? request.commentaire() : "Affecté au technicien #" + request.technicienId()
        );
    }

    public IncidentDto resoudre(Long id, TransitionIncidentRequest request, String auteurId) {
        Incident incident = findIncident(id);
        requireStatut(incident, "AFFECTE", "RESOLU");
        String comm = request != null ? request.commentaire() : null;
        return transition(incident, "RESOLU", auteurId, comm != null ? comm : "Incident résolu");
    }

    public IncidentDto cloturer(Long id, TransitionIncidentRequest request, String auteurId) {
        Incident incident = findIncident(id);
        requireStatut(incident, "RESOLU", "CLOTURE");
        incident.setDateCloture(LocalDateTime.now());
        String comm = request != null ? request.commentaire() : null;
        return transition(incident, "CLOTURE", auteurId, comm != null ? comm : "Incident clôturé");
    }

    @Transactional(readOnly = true)
    public List<HistoriqueIncidentDto> getHistorique(Long id) {
        findIncident(id);
        return historiqueRepository.findByIncidentIdOrderByDateChangementAsc(id)
            .stream()
            .map(HistoriqueIncidentDto::from)
            .toList();
    }

    private Incident findIncident(Long id) {
        return incidentRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Incident introuvable : " + id));
    }

    private void requireStatut(Incident incident, String expected, String target) {
        if (!expected.equals(incident.getStatut())) {
            throw new BusinessException(
                "Transition invalide : impossible de passer de " + incident.getStatut() + " à " + target
            );
        }
    }

    private IncidentDto transition(Incident incident, String nouveauStatut, String auteurId, String commentaire) {
        String ancien = incident.getStatut();
        incident.setStatut(nouveauStatut);
        Incident saved = incidentRepository.save(incident);
        saved = triggerGraveAlertIfNeeded(saved);

        HistoriqueIncident hist = new HistoriqueIncident();
        hist.setIncident(saved);
        hist.setAncienStatut(ancien);
        hist.setNouveauStatut(nouveauStatut);
        hist.setAuteurId(auteurId == null || auteurId.isBlank() ? "system" : auteurId);
        hist.setCommentaire(commentaire);
        historiqueRepository.save(hist);

        return IncidentDto.from(saved);
    }
}
