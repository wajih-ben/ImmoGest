package com.immogest.ms.incidentservice.controller;

import com.immogest.ms.incidentservice.dto.IncidentDeclareRequest;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents")
@Tag(name = "Incidents (F-19..F-21)", description = "Déclaration et suivi des incidents locataires")
public class IncidentController {

    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LOCATAIRE', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Déclarer un incident (F-19)")
    public ResponseEntity<IncidentDto> declarer(
        @Valid @RequestBody IncidentDeclareRequest request,
        Authentication auth
    ) {
        String auteur = auth != null ? auth.getName() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(service.declarer(request, auteur));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'LOCATAIRE')")
    @Operation(summary = "Lister les incidents (paginés, filtrables par bienId)")
    public Page<IncidentDto> list(
        @RequestParam(required = false) Long bienId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(bienId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'LOCATAIRE')")
    @Operation(summary = "Consulter un incident par ID")
    public IncidentDto getById(@PathVariable Long id) {
        return service.getById(id);
    }
}
