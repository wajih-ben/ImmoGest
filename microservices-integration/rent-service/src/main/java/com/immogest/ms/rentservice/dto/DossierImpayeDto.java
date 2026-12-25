package com.immogest.ms.rentservice.dto;

import com.immogest.ms.rentservice.entity.DossierImpaye;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DossierImpayeDto(
    Long id,
    Long appelLoyerId,
    Long bailId,
    String statutGarantie,
    BigDecimal montantCouvert,
    BigDecimal plafondAnnuelRestant,
    boolean procedureRecouvrement,
    Integer nbTentativesSoap,
    LocalDateTime dateMaj
) {
    public static DossierImpayeDto fromEntity(DossierImpaye entity) {
        return new DossierImpayeDto(
            entity.getId(),
            entity.getAppelLoyerId(),
            entity.getBailId(),
            entity.getStatutGarantie(),
            entity.getMontantCouvert(),
            entity.getPlafondAnnuelRestant(),
            entity.isProcedureRecouvrement(),
            entity.getNbTentativesSoap(),
            entity.getDateMaj()
        );
    }
}
