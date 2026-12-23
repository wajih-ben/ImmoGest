package com.immogest.core.dto;

import java.math.BigDecimal;

/** Fields safe to show in a property listing. */
public record BienSummaryDto(
        Long id,
        String reference,
        String typeCode,
        String ville,
        String quartier,
        BigDecimal surface,
        Integer nbPieces,
        BigDecimal loyerBase,
        BigDecimal charges
) {
}
