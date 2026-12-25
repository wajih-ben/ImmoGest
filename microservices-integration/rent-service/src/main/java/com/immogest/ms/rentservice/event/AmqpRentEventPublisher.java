package com.immogest.ms.rentservice.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Publie AppelLoyerEmis sur immogest.events.topic (F-22, CONTRAT-E1-E3.md).
 */
@Component
public class AmqpRentEventPublisher implements RentEventPublisher {

    public static final String EVENTS_TOPIC = "immogest.events.topic";
    private static final Logger LOG = LoggerFactory.getLogger(AmqpRentEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AmqpRentEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
    }

    @Override
    public void publishAppelLoyerEmis(
        Long appelLoyerId,
        Long bailId,
        Long locataireId,
        Integer mois,
        Integer annee,
        BigDecimal montantTotal
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("appelLoyerId", appelLoyerId);
        payload.put("bailId", bailId);
        payload.put("locataireId", locataireId);
        payload.put("mois", mois);
        payload.put("annee", annee);
        payload.put("montantTotal", montantTotal);

        Map<String, Object> envelope = Map.of(
            "eventId", UUID.randomUUID().toString(),
            "eventType", "AppelLoyerEmis",
            "schemaVersion", 1,
            "occurredAt", Instant.now().toString(),
            "correlationId", UUID.randomUUID().toString(),
            "aggregateId", String.valueOf(appelLoyerId),
            "payload", payload
        );

        if (rabbitTemplate == null) {
            LOG.info("Broker AMQP non configure localement - evenement AppelLoyerEmis simule : {}", envelope);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(EVENTS_TOPIC, "AppelLoyerEmis", envelope);
        } catch (Exception ex) {
            LOG.warn("Impossible de publier AppelLoyerEmis sur {} : {}", EVENTS_TOPIC, ex.getMessage());
        }
    }
}
