package com.immogest.ms.maintenanceservice.dto;

import java.util.List;

/**
 * Réponse officielle du contrat E1 <-> E3 pour RM-04 :
 * GET /api/v1/maintenance/diagnostics/biens/{bienId}/eligibility
 */
public record DiagnosticEligibilityDto(
    Long bienId,
    boolean eligibleLocation,
    List<String> diagnosticsExpires
) {}
