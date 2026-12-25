package com.immogest.ms.rentservice.dto;

import com.immogest.ms.rentservice.entity.ReversementProprietaire;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ReversementDto(
    Long id,
    Long proprietaireId,
    Long bienId,
    Integer mois,
    Integer annee,
    BigDecimal montantBrut,
    BigDecimal honorairesAgence,
    BigDecimal montantNet,
    String statut,
    LocalDate dateReversement
) {
    public static ReversementDto fromEntity(ReversementProprietaire entity) {
        return new ReversementDto(
            entity.getId(),
            entity.getProprietaireId(),
            entity.getBienId(),
            entity.getMois(),
            entity.getAnnee(),
            entity.getMontantBrut(),
            entity.getHonorairesAgence(),
            entity.getMontantNet(),
            entity.getStatut(),
            entity.getDateReversement()
        );
    }
}
