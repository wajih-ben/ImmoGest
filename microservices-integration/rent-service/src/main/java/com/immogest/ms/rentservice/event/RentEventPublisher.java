package com.immogest.ms.rentservice.event;

import java.math.BigDecimal;

public interface RentEventPublisher {

    void publishAppelLoyerEmis(
        Long appelLoyerId,
        Long bailId,
        Long locataireId,
        Integer mois,
        Integer annee,
        BigDecimal montantTotal
    );
}
