package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record DiagnosticRequest(
    @NotNull(message = "Le bien est obligatoire")
    Long bienId,

    @NotBlank(message = "Le type de diagnostic est obligatoire")
    @Size(max = 80)
    String typeDiagnostic,

    @NotNull(message = "La date d'expiration est obligatoire")
    LocalDate dateExpiration,

    Boolean bloquantLocation
) {}
