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

    void publishPaiementRecu(
        Long paiementId,
        Long appelLoyerId,
        Long bailId,
        BigDecimal montant,
        String statutAppel,
        String refQuittancePdf
    );

    void publishLoyerImpayeDetecte(
        Long dossierImpayeId,
        Long appelLoyerId,
        Long bailId,
        String statutGarantie,
        boolean procedureRecouvrement
    );

    void publishReversementEffectue(
        Long reversementId,
        Long proprietaireId,
        Long bienId,
        Integer mois,
        Integer annee,
        BigDecimal montantNet
    );
}
