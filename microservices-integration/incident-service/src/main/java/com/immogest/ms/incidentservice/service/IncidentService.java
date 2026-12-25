package com.immogest.ms.incidentservice.service;

import com.immogest.ms.incidentservice.dto.IncidentDeclareRequest;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.exception.ResourceNotFoundException;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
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

    public IncidentService(
        IncidentRepository incidentRepository,
        HistoriqueIncidentRepository historiqueRepository
    ) {
        this.incidentRepository = incidentRepository;
        this.historiqueRepository = historiqueRepository;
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
        Incident incident = incidentRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Incident introuvable : " + id));
        return IncidentDto.from(incident);
    }
}
