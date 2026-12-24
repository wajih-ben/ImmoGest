package com.immogest.ms.maintenanceservice.service;

import com.immogest.ms.maintenanceservice.dto.PrestataireDto;
import com.immogest.ms.maintenanceservice.dto.PrestataireRequest;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.ResourceNotFoundException;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PrestataireService {

    private final PrestataireRepository repository;

    public PrestataireService(PrestataireRepository repository) {
        this.repository = repository;
    }

    public PrestataireDto create(PrestataireRequest request) {
        Prestataire entity = new Prestataire();
        applyFields(entity, request);
        entity.setActif(true);
        return PrestataireDto.from(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<PrestataireDto> list(boolean actifOnly, String specialite) {
        List<Prestataire> list;
        if (specialite != null && !specialite.isBlank()) {
            list = repository.findBySpecialiteIgnoreCaseAndActifTrueOrderByNomAsc(specialite.trim());
        } else if (actifOnly) {
            list = repository.findByActifTrueOrderByNomAsc();
        } else {
            list = repository.findAll();
        }
        return list.stream().map(PrestataireDto::from).toList();
    }

    @Transactional(readOnly = true)
    public PrestataireDto getById(Long id) {
        return PrestataireDto.from(findEntity(id));
    }

    public PrestataireDto update(Long id, PrestataireRequest request) {
        Prestataire entity = findEntity(id);
        applyFields(entity, request);
        return PrestataireDto.from(repository.save(entity));
    }

    /** Archivage logique (préserve l'historique des interventions et coûts F-18). */
    public PrestataireDto desactiver(Long id) {
        Prestataire entity = findEntity(id);
        entity.setActif(false);
        return PrestataireDto.from(repository.save(entity));
    }

    private Prestataire findEntity(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Prestataire introuvable : " + id));
    }

    private void applyFields(Prestataire entity, PrestataireRequest request) {
        entity.setNom(request.nom().trim());
        entity.setSpecialite(request.specialite().trim());
        entity.setEmail(request.email().trim());
        entity.setTelephone(request.telephone() == null ? null : request.telephone().trim());
    }
}
