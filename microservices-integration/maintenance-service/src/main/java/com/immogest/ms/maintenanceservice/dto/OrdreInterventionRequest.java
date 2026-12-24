package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrdreInterventionRequest(
    @NotNull(message = "Le bien est obligatoire")
    Long bienId,

    Long incidentId,

    Long prestataireId,

    @NotBlank(message = "Le titre est obligatoire")
    @Size(max = 150)
    String titre,

    String description
) {}
