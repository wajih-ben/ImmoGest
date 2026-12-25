package com.immogest.ms.rentservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record AppelLoyerRequest(
    @NotNull(message = "bailId est obligatoire")
    Long bailId,
    @NotNull(message = "locataireId est obligatoire")
    Long locataireId,
    @NotNull(message = "mois est obligatoire")
    @Min(value = 1, message = "mois doit etre entre 1 et 12")
    @Max(value = 12, message = "mois doit etre entre 1 et 12")
    Integer mois,
    @NotNull(message = "annee est obligatoire")
    @Min(value = 2000, message = "annee invalide")
    Integer annee,
    @NotNull(message = "montantLoyer est obligatoire")
    BigDecimal montantLoyer,
    BigDecimal montantCharges,
    LocalDate dateEcheance
) {
}
