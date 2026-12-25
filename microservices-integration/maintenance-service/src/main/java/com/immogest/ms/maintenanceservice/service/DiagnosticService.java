package com.immogest.ms.maintenanceservice.service;

import com.immogest.ms.maintenanceservice.dto.DiagnosticDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticEligibilityDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticRequest;
import com.immogest.ms.maintenanceservice.entity.AlerteDiagnostic;
import com.immogest.ms.maintenanceservice.event.MaintenanceEventPublisher;
import com.immogest.ms.maintenanceservice.repository.AlerteDiagnosticRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DiagnosticService {

    private final AlerteDiagnosticRepository repository;
    private final MaintenanceEventPublisher eventPublisher;

    public DiagnosticService(
        AlerteDiagnosticRepository repository,
        MaintenanceEventPublisher eventPublisher
    ) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public DiagnosticDto enregistrer(DiagnosticRequest request) {
        AlerteDiagnostic entity = new AlerteDiagnostic();
        entity.setBienId(request.bienId());
        entity.setTypeDiagnostic(request.typeDiagnostic().trim().toUpperCase());
        entity.setDateExpiration(request.dateExpiration());
        entity.setBloquantLocation(request.bloquantLocation() == null || request.bloquantLocation());
        entity.setAlerteEnvoyee(false);
        return DiagnosticDto.from(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<DiagnosticDto> listByBien(Long bienId) {
        return repository.findByBienIdOrderByDateExpirationAsc(bienId)
            .stream()
            .map(DiagnosticDto::from)
            .toList();
    }

    /**
     * Règle RM-04 : Un bien dont un diagnostic obligatoire est expiré ne peut jamais être mis en location.
     */
    @Transactional(readOnly = true)
    public DiagnosticEligibilityDto verifierEligibiliteLocation(Long bienId) {
        LocalDate today = LocalDate.now();
        List<String> expires = repository.findByBienIdOrderByDateExpirationAsc(bienId)
            .stream()
            .filter(d -> Boolean.TRUE.equals(d.getBloquantLocation()) && d.getDateExpiration().isBefore(today))
            .map(AlerteDiagnostic::getTypeDiagnostic)
            .distinct()
            .toList();
        return new DiagnosticEligibilityDto(bienId, expires.isEmpty(), expires);
    }

    public int scanAndAlertExpired() {
        List<AlerteDiagnostic> expired = repository.findByDateExpirationBeforeAndAlerteEnvoyeeFalse(LocalDate.now());
        for (AlerteDiagnostic diag : expired) {
            if (eventPublisher != null) {
                eventPublisher.publishDiagnosticExpire(
                    diag.getBienId(), diag.getTypeDiagnostic(), diag.getDateExpiration()
                );
            }
            diag.setAlerteEnvoyee(true);
            repository.save(diag);
        }
        return expired.size();
    }
}
