package com.immogest.ms.notificationservice.dto;

import com.immogest.ms.notificationservice.document.NotificationDocument;
import java.time.Instant;

public record NotificationDto(
    String id,
    Long destinataireId,
    String role,
    String canal,
    String typeEvenement,
    String titre,
    String contenu,
    boolean lu,
    String statutEnvoi,
    Instant dateCreation
) {
    public static NotificationDto fromDocument(NotificationDocument doc) {
        return new NotificationDto(
            doc.getId(),
            doc.getDestinataireId(),
            doc.getRole(),
            doc.getCanal(),
            doc.getTypeEvenement(),
            doc.getTitre(),
            doc.getContenu(),
            doc.isLu(),
            doc.getStatutEnvoi(),
            doc.getDateCreation()
        );
    }
}
