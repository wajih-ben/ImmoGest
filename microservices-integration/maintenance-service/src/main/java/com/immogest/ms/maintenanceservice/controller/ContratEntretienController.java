package com.immogest.ms.maintenanceservice.controller;

import com.immogest.ms.maintenanceservice.dto.ContratEntretienDto;
import com.immogest.ms.maintenanceservice.dto.ContratEntretienRequest;
import com.immogest.ms.maintenanceservice.service.ContratEntretienService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/maintenance/contrats")
@Tag(name = "Contrats d'entretien (F-15)", description = "Gestion des contrats d'entretien par bien et prestataire")
public class ContratEntretienController {

    private final ContratEntretienService service;

    public ContratEntretienController(ContratEntretienService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Créer un contrat d'entretien")
    public ResponseEntity<ContratEntretienDto> create(@Valid @RequestBody ContratEntretienRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Lister les contrats d'entretien")
    public List<ContratEntretienDto> list(
        @RequestParam(required = false) Long bienId,
        @RequestParam(required = false) Long prestataireId
    ) {
        return service.list(bienId, prestataireId);
    }

    @PatchMapping("/{id}/resilier")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Résilier un contrat d'entretien")
    public ContratEntretienDto resilier(@PathVariable Long id) {
        return service.resilier(id);
    }
}
