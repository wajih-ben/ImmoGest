package com.immogest.ms.maintenanceservice.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Publie les événements métier de maintenance-service sur immogest.events.topic
 * selon l'enveloppe officielle définie dans CONTRAT-E1-E3.md.
 */
@Component
public class AmqpMaintenanceEventPublisher implements MaintenanceEventPublisher {

    public static final String EVENTS_TOPIC = "immogest.events.topic";
    private static final Logger LOG = LoggerFactory.getLogger(AmqpMaintenanceEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AmqpMaintenanceEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
    }

    @Override
    public void publishDevisEleveSoumis(Long devisId, Long ordreInterventionId, Long bienId, BigDecimal montant) {
        sendEvent("DevisEleveSoumis", String.valueOf(ordreInterventionId), Map.of(
            "devisId", devisId,
            "ordreInterventionId", ordreInterventionId,
            "bienId", bienId,
            "montant", montant
        ));
    }

    @Override
    public void publishDiagnosticExpire(Long bienId, String typeDiagnostic, LocalDate dateExpiration) {
        sendEvent("DiagnosticExpire", String.valueOf(bienId), Map.of(
            "bienId", bienId,
            "typeDiagnostic", typeDiagnostic,
            "dateExpiration", dateExpiration.toString()
        ));
    }

    private void sendEvent(String eventType, String aggregateId, Map<String, Object> payload) {
        Map<String, Object> envelope = Map.of(
            "eventId", UUID.randomUUID().toString(),
            "eventType", eventType,
            "schemaVersion", 1,
            "occurredAt", Instant.now().toString(),
            "correlationId", UUID.randomUUID().toString(),
            "aggregateId", aggregateId,
            "payload", payload
        );
        if (rabbitTemplate == null) {
            LOG.info("Broker AMQP non configuré localement — événement simulé {} : {}", eventType, envelope);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(EVENTS_TOPIC, eventType, envelope);
        } catch (Exception ex) {
            LOG.warn("Impossible de publier l'événement {} sur {} : {}", eventType, EVENTS_TOPIC, ex.getMessage());
        }
    }
}
