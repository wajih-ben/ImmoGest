package com.immogest.ms.incidentservice.dto;

import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import java.time.LocalDateTime;

public record HistoriqueIncidentDto(
    Long id,
    Long incidentId,
    String ancienStatut,
    String nouveauStatut,
    String auteurId,
    String commentaire,
    LocalDateTime dateChangement
) {
    public static HistoriqueIncidentDto from(HistoriqueIncident entity) {
        return new HistoriqueIncidentDto(
            entity.getId(),
            entity.getIncident().getId(),
            entity.getAncienStatut(),
            entity.getNouveauStatut(),
            entity.getAuteurId(),
            entity.getCommentaire(),
            entity.getDateChangement()
        );
    }
}
