package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LeaseDraftRequest(Long bienId, Long candidatureId, Integer expectedBienVersion,
                                String reference, LocalDate dateDebut, LocalDate dateFin,
                                BigDecimal depotGarantie, BigDecimal indiceRevisionPercent) {
}
