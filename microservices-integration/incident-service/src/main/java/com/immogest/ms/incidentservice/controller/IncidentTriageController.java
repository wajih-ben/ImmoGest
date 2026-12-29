package com.immogest.ms.incidentservice.controller;

import com.immogest.ms.incidentservice.dto.IncidentTriageRequest;
import com.immogest.ms.incidentservice.dto.IncidentTriageSuggestion;
import com.immogest.ms.incidentservice.service.IncidentTriageAiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/incidents")
@Tag(name = "Triage IA Incidents (F-21 / RM-05)", description = "Pré-diagnostic et triage IA des incidents")
public class IncidentTriageController {

    private final IncidentTriageAiService triageAiService;

    public IncidentTriageController(IncidentTriageAiService triageAiService) {
        this.triageAiService = triageAiService;
    }

    @PostMapping("/triage")
    @PreAuthorize("hasAnyRole('LOCATAIRE', 'GESTIONNAIRE', 'TECHNICIEN', 'ADMIN')")
    @Operation(summary = "Analyser une description d'incident (triage IA + consignes RM-05)")
    public ResponseEntity<IncidentTriageSuggestion> triage(@Valid @RequestBody IncidentTriageRequest request) {
        return ResponseEntity.ok(triageAiService.analyze(request));
    }
}
