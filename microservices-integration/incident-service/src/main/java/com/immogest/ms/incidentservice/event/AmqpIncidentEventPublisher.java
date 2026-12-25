package com.immogest.ms.incidentservice.event;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Publie IncidentGraveDeclare sur immogest.events.topic (RM-05, CONTRAT-E1-E3.md).
 */
@Component
public class AmqpIncidentEventPublisher implements IncidentEventPublisher {

    public static final String EVENTS_TOPIC = "immogest.events.topic";
    private static final Logger LOG = LoggerFactory.getLogger(AmqpIncidentEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AmqpIncidentEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
    }

    @Override
    public void publishIncidentGrave(
        Long incidentId,
        Long bienId,
        Long technicienId,
        String categorie,
        LocalDateTime dateDeclaration
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("incidentId", incidentId);
        payload.put("bienId", bienId);
        if (technicienId != null) {
            payload.put("technicienId", technicienId);
        }
        payload.put("categorie", categorie);
        payload.put("dateDeclaration", dateDeclaration != null ? dateDeclaration.toString() : Instant.now().toString());

        Map<String, Object> envelope = Map.of(
            "eventId", UUID.randomUUID().toString(),
            "eventType", "IncidentGraveDeclare",
            "schemaVersion", 1,
            "occurredAt", Instant.now().toString(),
            "correlationId", UUID.randomUUID().toString(),
            "aggregateId", String.valueOf(incidentId),
            "payload", payload
        );

        if (rabbitTemplate == null) {
            LOG.info("Broker AMQP non configuré localement — alerte RM-05 simulée : {}", envelope);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(EVENTS_TOPIC, "IncidentGraveDeclare", envelope);
        } catch (Exception ex) {
            LOG.warn("Impossible de publier IncidentGraveDeclare sur {} : {}", EVENTS_TOPIC, ex.getMessage());
        }
    }
}
