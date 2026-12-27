package com.immogest.ms.maintenanceservice.controller;

import com.immogest.ms.maintenanceservice.dto.DiagnosticDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticEligibilityDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticRequest;
import com.immogest.ms.maintenanceservice.service.DiagnosticService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/maintenance/diagnostics")
@Tag(name = "Diagnostics & RM-04 (F-17)", description = "Suivi des diagnostics obligatoires et contrôle d'éligibilité location")
public class DiagnosticController {

    private final DiagnosticService service;

    public DiagnosticController(DiagnosticService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN')")
    @Operation(summary = "Enregistrer un diagnostic pour un bien")
    public ResponseEntity<DiagnosticDto> enregistrer(@Valid @RequestBody DiagnosticRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.enregistrer(request));
    }

    @GetMapping("/biens/{bienId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Lister les diagnostics d'un bien")
    public List<DiagnosticDto> listByBien(@PathVariable Long bienId) {
        return service.listByBien(bienId);
    }

    @GetMapping("/biens/{bienId}/eligibility")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'SERVICE')")
    @Operation(summary = "Vérifier si un bien est éligible à la location (RM-04 — contrat E1)")
    public DiagnosticEligibilityDto verifierEligibilite(@PathVariable Long bienId) {
        return service.verifierEligibiliteLocation(bienId);
    }

    @PostMapping("/scan-alertes")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Déclencher le scan des diagnostics expirés et émettre les alertes")
    public Map<String, Integer> scanAlertes() {
        return Map.of("alertesEnvoyees", service.scanAndAlertExpired());
    }
}
