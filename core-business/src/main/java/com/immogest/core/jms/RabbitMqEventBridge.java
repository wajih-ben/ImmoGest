package com.immogest.core.jms;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;
import jakarta.jms.JMSContext;
import jakarta.jms.Topic;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bridges E1's Jakarta EE JMS topic (java:/jms/topic/ImmoGestEvents)
 * with RabbitMQ's canonical topic exchange (immogest.events.topic) for E1 <-> E3 integration.
 */
@Singleton
@Startup
public class RabbitMqEventBridge {

    public static final String EVENTS_EXCHANGE = "immogest.events.topic";
    public static final String CORE_INBOUND_QUEUE = "immogest.core.events";

    private static final Logger LOGGER = Logger.getLogger(RabbitMqEventBridge.class.getName());

    @Inject
    private JMSContext jms;

    @Resource(lookup = "java:/jms/topic/ImmoGestEvents")
    private Topic eventsTopic;

    private final String host;
    private final int port;
    private final String username;
    private final String password;

    private volatile Connection consumerConnection;
    private volatile Channel consumerChannel;

    public RabbitMqEventBridge() {
        this(
                trimToNull(System.getenv("RABBITMQ_HOST")),
                parsePort(System.getenv("RABBITMQ_PORT"), 5672),
                defaultIfBlank(System.getenv("BROKER_USER"), "guest"),
                defaultIfBlank(System.getenv("BROKER_PASSWORD"), "guest")
        );
    }

    RabbitMqEventBridge(String host, int port, String username, String password) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
    }

    RabbitMqEventBridge(String host, int port, String username, String password,
                        JMSContext jms, Topic eventsTopic) {
        this(host, port, username, password);
        this.jms = jms;
        this.eventsTopic = eventsTopic;
    }

    public boolean isEnabled() {
        return host != null && !host.isBlank();
    }

    @PostConstruct
    public void startInboundConsumer() {
        if (!isEnabled()) {
            LOGGER.info("RabbitMqEventBridge disabled (RABBITMQ_HOST not set)");
            return;
        }
        Thread starter = new Thread(this::connectAndConsume, "immogest-rabbitmq-bridge");
        starter.setDaemon(true);
        starter.start();
    }

    @PreDestroy
    public void stopInboundConsumer() {
        closeQuietly(consumerChannel);
        closeQuietly(consumerConnection);
    }

    public boolean publishToTopic(String eventType, String envelopeJson) {
        if (!isEnabled()) {
            return false;
        }
        if (eventType == null || eventType.isBlank() || envelopeJson == null || envelopeJson.isBlank()) {
            throw new IllegalArgumentException("Event type and payload are required");
        }
        ConnectionFactory factory = buildConnectionFactory();
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {
            declareTopology(channel);
            AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                    .contentType("application/json")
                    .deliveryMode(2)
                    .build();
            channel.basicPublish(
                    EVENTS_EXCHANGE,
                    eventType,
                    props,
                    envelopeJson.getBytes(StandardCharsets.UTF_8)
            );
            return true;
        } catch (IOException | TimeoutException ex) {
            LOGGER.log(Level.WARNING,
                    "Failed to publish event {0} to RabbitMQ {1}: {2}",
                    new Object[]{eventType, EVENTS_EXCHANGE, ex.getMessage()});
            return false;
        }
    }

    void forwardInboundToJms(String jsonEnvelope) {
        if (jsonEnvelope == null || jsonEnvelope.isBlank()) {
            return;
        }
        if (jms == null || eventsTopic == null) {
            LOGGER.warning("JMSContext or ImmoGestEvents topic unavailable; dropping inbound RabbitMQ event");
            return;
        }
        jms.createProducer().send(eventsTopic, jsonEnvelope);
    }

    void declareTopology(Channel channel) throws IOException {
        channel.exchangeDeclare(EVENTS_EXCHANGE, BuiltinExchangeType.TOPIC, true);
        channel.queueDeclare(EVENTS_EXCHANGE, true, false, false, null);
        channel.queueBind(EVENTS_EXCHANGE, EVENTS_EXCHANGE, "#");
        channel.queueDeclare(CORE_INBOUND_QUEUE, true, false, false, null);
        channel.queueBind(CORE_INBOUND_QUEUE, EVENTS_EXCHANGE, "RecouvrementOuvert");
        channel.queueBind(CORE_INBOUND_QUEUE, EVENTS_EXCHANGE, "EligibiliteModifiee");
    }

    private void connectAndConsume() {
        try {
            ConnectionFactory factory = buildConnectionFactory();
            consumerConnection = factory.newConnection("immogest-core-bridge");
            consumerChannel = consumerConnection.createChannel();
            declareTopology(consumerChannel);
            DeliverCallback callback = (consumerTag, delivery) -> {
                String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
                try {
                    forwardInboundToJms(body);
                    consumerChannel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
                } catch (RuntimeException ex) {
                    LOGGER.log(Level.WARNING, "Error forwarding RabbitMQ event to JMS", ex);
                    consumerChannel.basicNack(delivery.getEnvelope().getDeliveryTag(), false, false);
                }
            };
            consumerChannel.basicConsume(CORE_INBOUND_QUEUE, false, callback, consumerTag -> {});
            LOGGER.info("RabbitMqEventBridge connected to " + host + ":" + port);
        } catch (IOException | TimeoutException ex) {
            LOGGER.log(Level.WARNING, "RabbitMqEventBridge unable to connect to RabbitMQ: {0}", ex.getMessage());
        }
    }

    private ConnectionFactory buildConnectionFactory() {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host);
        factory.setPort(port);
        factory.setUsername(username);
        factory.setPassword(password);
        factory.setConnectionTimeout(3000);
        return factory;
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // Ignore shutdown cleanup errors
            }
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String defaultIfBlank(String value, String fallback) {
        String trimmed = trimToNull(value);
        return trimmed != null ? trimmed : fallback;
    }

    private static int parsePort(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
