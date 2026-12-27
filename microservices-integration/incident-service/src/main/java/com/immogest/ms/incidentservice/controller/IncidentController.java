package com.immogest.ms.incidentservice.controller;

import com.immogest.ms.incidentservice.dto.*;
import com.immogest.ms.incidentservice.security.OwnershipGuard;
import com.immogest.ms.incidentservice.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
        OwnershipGuard.checkDeclareLocataire(auth, request.locataireId());
        String auteur = auth != null ? auth.getName() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(service.declarer(request, auteur));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'LOCATAIRE')")
    @Operation(summary = "Lister les incidents (paginés, filtrables par bienId)")
    public Page<IncidentDto> list(
        @RequestParam(required = false) Long bienId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Authentication auth
    ) {
        Page<IncidentDto> result = service.list(bienId, page, size);
        OwnershipGuard.checkIncidentPage(auth, result);
        return result;
    }

    @GetMapping("/prioritaires")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN')")
    @Operation(summary = "Lister les incidents actifs priorisés (GRAVE en premier) (F-21)")
    public List<IncidentDto> listPrioritaires() {
        return service.listPrioritaires();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'LOCATAIRE')")
    @Operation(summary = "Consulter un incident par ID")
    public IncidentDto getById(@PathVariable Long id, Authentication auth) {
        IncidentDto dto = service.getById(id);
        OwnershipGuard.checkIncidentAccess(auth, dto);
        return dto;
    }

    @PatchMapping("/{id}/qualifier")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Qualifier un incident (DECLARE -> QUALIFIE)")
    public IncidentDto qualifier(
        @PathVariable Long id,
        @RequestBody(required = false) QualificationIncidentRequest request,
        Authentication auth
    ) {
        return service.qualifier(id, request, auth != null ? auth.getName() : null);
    }

    @PatchMapping("/{id}/affecter")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Affecter un technicien (QUALIFIE -> AFFECTE)")
    public IncidentDto affecter(
        @PathVariable Long id,
        @Valid @RequestBody AffectationIncidentRequest request,
        Authentication auth
    ) {
        return service.affecter(id, request, auth != null ? auth.getName() : null);
    }

    @PatchMapping("/{id}/resoudre")
    @PreAuthorize("hasAnyRole('TECHNICIEN', 'GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Marquer un incident comme résolu (AFFECTE -> RESOLU)")
    public IncidentDto resoudre(
        @PathVariable Long id,
        @RequestBody(required = false) TransitionIncidentRequest request,
        Authentication auth
    ) {
        return service.resoudre(id, request, auth != null ? auth.getName() : null);
    }

    @PatchMapping("/{id}/cloturer")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN', 'LOCATAIRE')")
    @Operation(summary = "Clôturer un incident (RESOLU -> CLOTURE)")
    public IncidentDto cloturer(
        @PathVariable Long id,
        @RequestBody(required = false) TransitionIncidentRequest request,
        Authentication auth
    ) {
        OwnershipGuard.checkIncidentAccess(auth, service.getById(id));
        return service.cloturer(id, request, auth != null ? auth.getName() : null);
    }

    @GetMapping("/{id}/historique")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'TECHNICIEN', 'PROPRIETAIRE', 'LOCATAIRE')")
    @Operation(summary = "Consulter l'historique des transitions d'un incident")
    public List<HistoriqueIncidentDto> getHistorique(@PathVariable Long id, Authentication auth) {
        OwnershipGuard.checkIncidentAccess(auth, service.getById(id));
        return service.getHistorique(id);
    }
}
