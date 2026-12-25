package com.immogest.ms.rentservice.soap;

import java.math.BigDecimal;

public interface GarantieSoapClient {

    GarantieDecision declareImpaye(Long bailId, Long appelLoyerId, BigDecimal montantDu);
}
