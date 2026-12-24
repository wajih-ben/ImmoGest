package com.immogest.ms.maintenanceservice.dto;

import com.immogest.ms.maintenanceservice.entity.ContratEntretien;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ContratEntretienDto(
    Long id,
    Long prestataireId,
    String prestataireNom,
    Long bienId,
    String reference,
    LocalDate dateDebut,
    LocalDate dateFin,
    BigDecimal montantAnnuel,
    String statut,
    LocalDateTime createdAt
) {
    public static ContratEntretienDto from(ContratEntretien entity) {
        return new ContratEntretienDto(
            entity.getId(),
            entity.getPrestataire().getId(),
            entity.getPrestataire().getNom(),
            entity.getBienId(),
            entity.getReference(),
            entity.getDateDebut(),
            entity.getDateFin(),
            entity.getMontantAnnuel(),
            entity.getStatut(),
            entity.getCreatedAt()
        );
    }
}
