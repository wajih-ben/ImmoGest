package com.immogest.ms.rentservice.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateScheduleRequest(
    @NotNull(message = "bailId est obligatoire")
    Long bailId,
    Long bienId,
    @NotNull(message = "locataireId est obligatoire")
    Long locataireId,
    Long proprietaireId,
    @NotNull(message = "dateDebut est obligatoire")
    LocalDate dateDebut,
    @NotNull(message = "dateFin est obligatoire")
    LocalDate dateFin,
    @NotNull(message = "loyerMensuel est obligatoire")
    BigDecimal loyerMensuel,
    BigDecimal chargesMensuelles,
    String idempotencyKey
) {
}
