package com.immogest.ms.incidentservice.dto;

import jakarta.validation.constraints.NotNull;

public record AffectationIncidentRequest(
    @NotNull(message = "Le technicien est obligatoire")
    Long technicienId,
    String commentaire
) {}
