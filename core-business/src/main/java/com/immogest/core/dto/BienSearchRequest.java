package com.immogest.core.dto;

import java.math.BigDecimal;

public record BienSearchRequest(
        String ville,
        String quartier,
        String typeCode,
        BigDecimal surfaceMin,
        BigDecimal surfaceMax,
        BigDecimal loyerMin,
        BigDecimal loyerMax,
        int page,
        int pageSize
) {
}
