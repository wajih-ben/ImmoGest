package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record ClotureInterventionRequest(
    @NotNull(message = "Le coût final est obligatoire")
    @PositiveOrZero(message = "Le coût final ne peut pas être négatif")
    BigDecimal coutFinal
) {}
