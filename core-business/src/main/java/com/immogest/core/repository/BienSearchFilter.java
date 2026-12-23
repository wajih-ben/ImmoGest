package com.immogest.core.repository;

import java.math.BigDecimal;

/** Search input for the internal property repository. Page numbers start at zero. */
public record BienSearchFilter(
        String ville,
        String quartier,
        String typeCode,
        BigDecimal surfaceMin,
        BigDecimal surfaceMax,
        BigDecimal loyerMin,
        BigDecimal loyerMax,
        String statut,
        int page,
        int pageSize
) {
    public BienSearchFilter {
        if (page < 0 || pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("Invalid page or page size");
        }
        if (surfaceMin != null && surfaceMin.signum() < 0
                || surfaceMax != null && surfaceMax.signum() < 0
                || loyerMin != null && loyerMin.signum() < 0
                || loyerMax != null && loyerMax.signum() < 0) {
            throw new IllegalArgumentException("Search bounds must not be negative");
        }
        if (surfaceMin != null && surfaceMax != null && surfaceMin.compareTo(surfaceMax) > 0
                || loyerMin != null && loyerMax != null && loyerMin.compareTo(loyerMax) > 0) {
            throw new IllegalArgumentException("Minimum search bound exceeds maximum");
        }
        Math.multiplyExact(page, pageSize);
    }
}
