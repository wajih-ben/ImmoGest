package com.immogest.ms.incidentservice.event;

import java.time.LocalDateTime;

public interface IncidentEventPublisher {
    void publishIncidentGrave(
        Long incidentId,
        Long bienId,
        Long technicienId,
        String categorie,
        LocalDateTime dateDeclaration
    );
}
