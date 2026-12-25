package com.immogest.core.jms;

import com.immogest.core.entity.Candidat;
import jakarta.ejb.ActivationConfigProperty;
import jakarta.ejb.MessageDriven;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.TextMessage;
import jakarta.json.Json;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import java.io.StringReader;

/** RM-06: maintains the core candidate block from rent-service events. */
@MessageDriven(activationConfig = {
        @ActivationConfigProperty(propertyName = "destinationLookup",
                propertyValue = "java:/jms/topic/ImmoGestEvents"),
        @ActivationConfigProperty(propertyName = "destinationType", propertyValue = "jakarta.jms.Topic"),
        @ActivationConfigProperty(propertyName = "subscriptionDurability", propertyValue = "Durable"),
        @ActivationConfigProperty(propertyName = "clientId", propertyValue = "immogest-core"),
        @ActivationConfigProperty(propertyName = "subscriptionName",
                propertyValue = "immogest-core-rent-eligibility")
})
public class RentEligibilityListener implements MessageListener {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Override
    public void onMessage(Message message) {
        if (!(message instanceof TextMessage textMessage)) {
            throw new IllegalArgumentException("Business event must be a JMS text message");
        }
        JsonObject event;
        try (JsonReader reader = Json.createReader(new StringReader(textMessage.getText()))) {
            event = reader.readObject();
        } catch (Exception invalidMessage) {
            throw new IllegalArgumentException("Invalid business event JSON", invalidMessage);
        }
        String eventType = event.getString("eventType", "");
        boolean blocked;
        if ("RecouvrementOuvert".equals(eventType)) {
            blocked = true;
        } else if ("EligibiliteModifiee".equals(eventType)) {
            blocked = false;
        } else {
            return;
        }
        if (event.getInt("schemaVersion", -1) != 1
                || event.getString("eventId", "").isBlank()
                || !event.containsKey("payload")) {
            throw new IllegalArgumentException("Unsupported or incomplete rent event");
        }
        JsonObject payload = event.getJsonObject("payload");
        if (payload == null || payload.getValueType() != JsonValue.ValueType.OBJECT
                || !(payload.get("locataireId") instanceof JsonNumber tenantId)
                || tenantId.longValueExact() <= 0
                || payload.getBoolean("bloqueImpayes", !blocked) != blocked) {
            throw new IllegalArgumentException("Invalid rent eligibility payload");
        }
        if (blocked && (!(payload.get("bailId") instanceof JsonNumber leaseId)
                || leaseId.longValueExact() <= 0)) {
            throw new IllegalArgumentException("Recovery event requires a lease ID");
        }
        if (!blocked) {
            // An older clearance event must not undo a newer recovery block.
            // Reject it for retry/DLQ until E3 offers current-state reconciliation.
            throw new IllegalStateException("Eligibility clearance requires current-state reconciliation");
        }
        Candidat candidate = entityManager.find(Candidat.class, tenantId.longValueExact(),
                LockModeType.PESSIMISTIC_WRITE);
        if (candidate == null) {
            throw new EntityNotFoundException("Candidate for rent event not found");
        }
        candidate.setBloqueImpayes(blocked);
    }
}
