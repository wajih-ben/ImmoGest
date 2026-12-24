package com.immogest.ms.maintenanceservice.dto;

import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrdreInterventionDto(
    Long id,
    Long bienId,
    Long incidentId,
    Long prestataireId,
    String prestataireNom,
    String titre,
    String description,
    String statut,
    BigDecimal coutFinal,
    LocalDateTime dateCreation,
    LocalDateTime dateCloture
) {
    public static OrdreInterventionDto from(OrdreIntervention entity) {
        return new OrdreInterventionDto(
            entity.getId(),
            entity.getBienId(),
            entity.getIncidentId(),
            entity.getPrestataire() == null ? null : entity.getPrestataire().getId(),
            entity.getPrestataire() == null ? null : entity.getPrestataire().getNom(),
            entity.getTitre(),
            entity.getDescription(),
            entity.getStatut(),
            entity.getCoutFinal(),
            entity.getDateCreation(),
            entity.getDateCloture()
        );
    }
}
