package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RentRevisionDto(Long leaseId, BigDecimal previousRent, BigDecimal newRent,
                              BigDecimal indexPercent, LocalDate revisionDate, Integer version) {
}
