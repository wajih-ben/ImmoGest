package com.immogest.ms.maintenanceservice.controller;

import com.immogest.ms.maintenanceservice.dto.*;
import com.immogest.ms.maintenanceservice.security.OwnershipGuard;
import com.immogest.ms.maintenanceservice.service.OrdreInterventionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/maintenance")
@Tag(name = "Ordres d'intervention & Devis (F-16)", description = "Gestion des ordres d'intervention, devis et validation propriétaire")
public class OrdreInterventionController {

    private final OrdreInterventionService service;

    public OrdreInterventionController(OrdreInterventionService service) {
        this.service = service;
    }

    @PostMapping("/interventions")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Créer un ordre d'intervention")
    public ResponseEntity<OrdreInterventionDto> createOrdre(@Valid @RequestBody OrdreInterventionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createOrdre(request));
    }

    @GetMapping("/interventions")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Lister les ordres d'intervention (paginés, filtrables par bienId)")
    public Page<OrdreInterventionDto> listOrdres(
        @RequestParam(required = false) Long bienId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Authentication auth
    ) {
        OwnershipGuard.checkBienAccess(auth, bienId);
        Page<OrdreInterventionDto> result = service.listOrdres(bienId, page, size);
        OwnershipGuard.checkOrdrePage(auth, result);
        return result;
    }

    @GetMapping("/interventions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Consulter un ordre d'intervention")
    public OrdreInterventionDto getOrdre(@PathVariable Long id, Authentication auth) {
        OrdreInterventionDto dto = service.getOrdre(id);
        OwnershipGuard.checkBienAccess(auth, dto.bienId());
        return dto;
    }

    @PostMapping("/interventions/{id}/devis")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Soumettre un devis pour un ordre d'intervention")
    public ResponseEntity<DevisDto> soumettreDevis(
        @PathVariable Long id,
        @Valid @RequestBody DevisRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.soumettreDevis(id, request));
    }

    @GetMapping("/interventions/{id}/devis")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE')")
    @Operation(summary = "Lister les devis d'un ordre d'intervention")
    public List<DevisDto> listDevis(@PathVariable Long id) {
        return service.listDevis(id);
    }

    @PatchMapping("/devis/{devisId}/valider")
    @PreAuthorize("hasAnyRole('PROPRIETAIRE', 'ADMIN')")
    @Operation(summary = "Valider un devis (Propriétaire ou Admin)")
    public DevisDto validerDevis(@PathVariable Long devisId, Authentication auth) {
        boolean parProprio = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_PROPRIETAIRE".equals(a.getAuthority()));
        return service.validerDevis(devisId, parProprio);
    }

    @PatchMapping("/devis/{devisId}/refuser")
    @PreAuthorize("hasAnyRole('PROPRIETAIRE', 'ADMIN', 'GESTIONNAIRE')")
    @Operation(summary = "Refuser un devis")
    public DevisDto refuserDevis(@PathVariable Long devisId) {
        return service.refuserDevis(devisId);
    }

    @PatchMapping("/interventions/{id}/cloturer")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN')")
    @Operation(summary = "Clôturer un ordre d'intervention avec le coût final")
    public OrdreInterventionDto cloturer(
        @PathVariable Long id,
        @Valid @RequestBody ClotureInterventionRequest request
    ) {
        return service.cloturer(id, request);
    }

    @GetMapping("/interventions/biens/{bienId}/historique-couts")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'PROPRIETAIRE', 'COMPTABLE', 'TECHNICIEN')")
    @Operation(summary = "Consulter l'historique des interventions et le coût total d'un bien (F-18)")
    public HistoriqueCoutsBienDto getHistoriqueEtCouts(
        @PathVariable Long bienId,
        @RequestParam(required = false) LocalDate dateDebut,
        @RequestParam(required = false) LocalDate dateFin,
        Authentication auth
    ) {
        OwnershipGuard.checkBienAccess(auth, bienId);
        return service.getHistoriqueEtCouts(bienId, dateDebut, dateFin);
    }
}
