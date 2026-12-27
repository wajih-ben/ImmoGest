package com.immogest.core.jms;

import jakarta.annotation.Resource;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.jms.JMSContext;
import jakarta.jms.Topic;
import jakarta.json.Json;
import jakarta.json.JsonObject;

import java.time.Instant;
import java.util.UUID;

/** Sends E1/E3 business event envelopes to the configured JMS topic. */
@Stateless
public class BusinessEventPublisher {
    @Inject
    private JMSContext jms;

    @Resource(lookup = "java:/jms/topic/ImmoGestEvents")
    private Topic events;

    @Inject
    private RabbitMqEventBridge rabbitMqBridge;

    public void publish(String eventType, String eventId, long aggregateId, JsonObject payload) {
        if (eventType == null || eventType.isBlank() || eventId == null || eventId.isBlank()
                || aggregateId <= 0 || payload == null) {
            throw new IllegalArgumentException("Invalid business event");
        }
        String envelope = Json.createObjectBuilder()
                .add("eventId", eventId)
                .add("eventType", eventType)
                .add("schemaVersion", 1)
                .add("occurredAt", Instant.now().toString())
                .add("correlationId", UUID.randomUUID().toString())
                .add("aggregateId", Long.toString(aggregateId))
                .add("payload", payload)
                .build().toString();
        jms.createProducer().send(events, envelope);
        if (rabbitMqBridge != null) {
            rabbitMqBridge.publishToTopic(eventType, envelope);
        }
    }
}
