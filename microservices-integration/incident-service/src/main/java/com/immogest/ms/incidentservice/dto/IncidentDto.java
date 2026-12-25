package com.immogest.ms.incidentservice.dto;

import com.immogest.ms.incidentservice.entity.Incident;
import java.time.LocalDateTime;

public record IncidentDto(
    Long id,
    String reference,
    Long bienId,
    Long bailId,
    Long locataireId,
    Long technicienId,
    String categorie,
    String gravite,
    String statut,
    String description,
    Boolean alerteGraveEnvoyee,
    LocalDateTime dateDeclaration,
    LocalDateTime dateCloture
) {
    public static IncidentDto from(Incident entity) {
        return new IncidentDto(
            entity.getId(),
            entity.getReference(),
            entity.getBienId(),
            entity.getBailId(),
            entity.getLocataireId(),
            entity.getTechnicienId(),
            entity.getCategorie(),
            entity.getGravite(),
            entity.getStatut(),
            entity.getDescription(),
            entity.getAlerteGraveEnvoyee(),
            entity.getDateDeclaration(),
            entity.getDateCloture()
        );
    }
}
