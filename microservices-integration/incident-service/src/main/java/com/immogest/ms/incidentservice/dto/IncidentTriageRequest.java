package com.immogest.ms.incidentservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IncidentTriageRequest(
    @NotBlank(message = "La description de l'incident est obligatoire")
    @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères")
    String description,

    @Size(max = 60, message = "La catégorie ne doit pas dépasser 60 caractères")
    String categorieOptionnelle
) {}
