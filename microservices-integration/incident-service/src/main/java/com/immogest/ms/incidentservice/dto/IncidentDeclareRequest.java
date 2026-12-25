package com.immogest.ms.incidentservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record IncidentDeclareRequest(
    @NotNull(message = "Le bien est obligatoire")
    Long bienId,

    @NotNull(message = "Le bail est obligatoire")
    Long bailId,

    @NotNull(message = "Le locataire est obligatoire")
    Long locataireId,

    @NotBlank(message = "La catégorie est obligatoire")
    @Size(max = 60)
    String categorie,

    String gravite,

    @NotBlank(message = "La description est obligatoire")
    String description
) {}
