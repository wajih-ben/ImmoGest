package com.immogest.core.jms;

import com.rabbitmq.client.Channel;
import jakarta.jms.JMSContext;
import jakarta.jms.JMSProducer;
import jakarta.jms.Topic;
import jakarta.json.Json;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitMqEventBridgeTest {

    @Test
    void disabledBridgeReturnsFalseWithoutConnecting() {
        RabbitMqEventBridge bridge = new RabbitMqEventBridge("", 5672, "guest", "guest");
        assertFalse(bridge.isEnabled());
        assertFalse(bridge.publishToTopic("BailSigne", "{\"eventType\":\"BailSigne\"}"));
    }

    @Test
    void enabledBridgeValidatesInputsAndDeclaresCanonicalTopology() throws Exception {
        RabbitMqEventBridge bridge = new RabbitMqEventBridge("localhost", 5672, "guest", "guest");
        assertTrue(bridge.isEnabled());
        assertThrows(IllegalArgumentException.class, () -> bridge.publishToTopic("", "{}"));
        assertThrows(IllegalArgumentException.class, () -> bridge.publishToTopic("BailSigne", ""));

        Channel channel = mock(Channel.class);
        bridge.declareTopology(channel);
        verify(channel).queueBind(
                RabbitMqEventBridge.CORE_INBOUND_QUEUE,
                RabbitMqEventBridge.EVENTS_EXCHANGE,
                "RecouvrementOuvert"
        );
        verify(channel).queueBind(
                RabbitMqEventBridge.CORE_INBOUND_QUEUE,
                RabbitMqEventBridge.EVENTS_EXCHANGE,
                "EligibiliteModifiee"
        );
    }

    @Test
    void inboundForwarderSendsJsonEnvelopeToJmsTopic() {
        JMSContext jms = mock(JMSContext.class);
        JMSProducer producer = mock(JMSProducer.class);
        Topic topic = mock(Topic.class);
        when(jms.createProducer()).thenReturn(producer);

        RabbitMqEventBridge bridge = new RabbitMqEventBridge("localhost", 5672, "guest", "guest", jms, topic);
        bridge.forwardInboundToJms("{\"eventType\":\"RecouvrementOuvert\"}");

        verify(producer).send(topic, "{\"eventType\":\"RecouvrementOuvert\"}");
    }

    @Test
    void businessEventPublisherForwardsToRabbitMqBridge() throws Exception {
        JMSContext jms = mock(JMSContext.class);
        JMSProducer producer = mock(JMSProducer.class);
        Topic topic = mock(Topic.class);
        RabbitMqEventBridge bridge = mock(RabbitMqEventBridge.class);
        when(jms.createProducer()).thenReturn(producer);

        BusinessEventPublisher publisher = new BusinessEventPublisher();
        setField(publisher, "jms", jms);
        setField(publisher, "events", topic);
        setField(publisher, "rabbitMqBridge", bridge);

        publisher.publish("BailSigne", "evt-1", 42L,
                Json.createObjectBuilder().add("bailId", 42L).build());

        verify(producer).send(eq(topic), anyString());
        verify(bridge).publishToTopic(eq("BailSigne"), anyString());
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
