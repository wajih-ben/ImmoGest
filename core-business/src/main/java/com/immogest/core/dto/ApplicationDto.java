package com.immogest.core.dto;

import java.math.BigDecimal;

public record ApplicationDto(Long id, Long bienId, Long candidatId, BigDecimal revenusFoyer,
                             boolean aGarant, String statut) {
}
