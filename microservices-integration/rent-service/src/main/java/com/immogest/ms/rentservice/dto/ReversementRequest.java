package com.immogest.ms.rentservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ReversementRequest(
    @NotNull(message = "proprietaireId est obligatoire")
    Long proprietaireId,
    @NotNull(message = "bienId est obligatoire")
    Long bienId,
    @NotNull(message = "mois est obligatoire")
    @Min(value = 1, message = "mois doit etre entre 1 et 12")
    @Max(value = 12, message = "mois doit etre entre 1 et 12")
    Integer mois,
    @NotNull(message = "annee est obligatoire")
    @Min(value = 2000, message = "annee invalide")
    Integer annee,
    @NotNull(message = "montantBrut est obligatoire")
    BigDecimal montantBrut,
    BigDecimal tauxHonoraires
) {
}
