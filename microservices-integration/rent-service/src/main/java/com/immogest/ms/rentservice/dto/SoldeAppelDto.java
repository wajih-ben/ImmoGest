package com.immogest.ms.rentservice.dto;

import java.math.BigDecimal;
import java.util.List;

public record SoldeAppelDto(
    Long appelLoyerId,
    Long bailId,
    BigDecimal montantTotal,
    BigDecimal totalPaye,
    BigDecimal resteAPayer,
    String statut,
    List<PaiementDto> paiements
) {
}
