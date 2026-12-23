package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LeaseDto(Long id, String reference, Long bienId, Long candidatureId,
                       Long locataireId, LocalDate dateDebut, LocalDate dateFin,
                       BigDecimal loyerMensuel, BigDecimal chargesMensuelles,
                       BigDecimal depotGarantie, BigDecimal indiceRevisionPercent, String statut) {
}
