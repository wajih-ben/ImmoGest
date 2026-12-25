package com.immogest.ms.rentservice.dto;

import com.immogest.ms.rentservice.entity.AppelLoyer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record AppelLoyerDto(
    Long id,
    Long bailId,
    Long locataireId,
    Integer mois,
    Integer annee,
    BigDecimal montantLoyer,
    BigDecimal montantCharges,
    BigDecimal montantTotal,
    LocalDate dateEcheance,
    String statut,
    LocalDateTime createdAt
) {
    public static AppelLoyerDto fromEntity(AppelLoyer entity) {
        return new AppelLoyerDto(
            entity.getId(),
            entity.getBailId(),
            entity.getLocataireId(),
            entity.getMois(),
            entity.getAnnee(),
            entity.getMontantLoyer(),
            entity.getMontantCharges(),
            entity.getMontantTotal(),
            entity.getDateEcheance(),
            entity.getStatut(),
            entity.getCreatedAt()
        );
    }
}
