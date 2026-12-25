package com.immogest.ms.rentservice.soap;

import java.math.BigDecimal;

public record GarantieDecision(
    String statutGarantie,
    BigDecimal montantCouvert,
    BigDecimal plafondAnnuelRestant,
    boolean soapDisponible,
    String motif
) {
}
