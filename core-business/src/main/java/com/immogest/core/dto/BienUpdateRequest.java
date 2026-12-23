package com.immogest.core.dto;

import java.math.BigDecimal;

/** Fields editable by the assigned manager while a property is available. */
public record BienUpdateRequest(
        String rue,
        String ville,
        String quartier,
        String codePostal,
        BigDecimal surface,
        Integer nbPieces,
        BigDecimal loyerBase,
        BigDecimal charges,
        Integer expectedVersion
) {
}
