package com.immogest.ms.rentservice.dto;

import com.immogest.ms.rentservice.entity.Paiement;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaiementDto(
    Long id,
    Long appelLoyerId,
    BigDecimal montant,
    String modePaiement,
    String refTransaction,
    String refQuittancePdf,
    LocalDateTime datePaiement
) {
    public static PaiementDto fromEntity(Paiement entity) {
        return new PaiementDto(
            entity.getId(),
            entity.getAppelLoyerId(),
            entity.getMontant(),
            entity.getModePaiement(),
            entity.getRefTransaction(),
            entity.getRefQuittancePdf(),
            entity.getDatePaiement()
        );
    }
}
