package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Manager-facing lease projection, including the version required by mutations. */
public record LeaseDetailsDto(Long id, String reference, Long bienId,
                              Long candidatureId, Long locataireId,
                              LocalDate dateDebut, LocalDate dateFin,
                              BigDecimal loyerMensuel, BigDecimal chargesMensuelles,
                              BigDecimal depotGarantie, BigDecimal indiceRevisionPercent,
                              String statut, Integer version) {
}
