package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Terms of another mandate for an existing owner. */
public record MandateTermsRequest(String reference, BigDecimal tauxHonoraires,
                                  LocalDate dateDebut, LocalDate dateFin) {
}
