package com.immogest.ms.maintenanceservice.controller;

import com.immogest.ms.maintenanceservice.dto.PrestataireDto;
import com.immogest.ms.maintenanceservice.dto.PrestataireRequest;
import com.immogest.ms.maintenanceservice.service.PrestataireService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/maintenance/prestataires")
@Tag(name = "Prestataires (F-15)", description = "Gestion du carnet de prestataires externes")
public class PrestataireController {

    private final PrestataireService service;

    public PrestataireController(PrestataireService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Créer un prestataire")
    public ResponseEntity<PrestataireDto> create(@Valid @RequestBody PrestataireRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Lister les prestataires")
    public List<PrestataireDto> list(
        @RequestParam(defaultValue = "true") boolean actifOnly,
        @RequestParam(required = false) String specialite
    ) {
        return service.list(actifOnly, specialite);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Consulter un prestataire par ID")
    public PrestataireDto getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Mettre à jour un prestataire")
    public PrestataireDto update(@PathVariable Long id, @Valid @RequestBody PrestataireRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/desactiver")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Désactiver logiquement un prestataire")
    public PrestataireDto desactiver(@PathVariable Long id) {
        return service.desactiver(id);
    }
}
