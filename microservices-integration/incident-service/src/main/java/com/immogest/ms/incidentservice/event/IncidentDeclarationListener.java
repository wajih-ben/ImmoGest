package com.immogest.ms.incidentservice.event;

import com.immogest.ms.incidentservice.dto.IncidentDeclareRequest;
import com.immogest.ms.incidentservice.service.IncidentService;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consommateur asynchrone des déclarations d'incidents (F-19)
 * sur la queue canonique immogest.incidents.queue (CONTRAT-E1-E3.md).
 */
@Component
public class IncidentDeclarationListener {

    public static final String INCIDENTS_QUEUE = "immogest.incidents.queue";
    private static final Logger LOG = LoggerFactory.getLogger(IncidentDeclarationListener.class);

    private final IncidentService incidentService;

    public IncidentDeclarationListener(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @RabbitListener(queues = INCIDENTS_QUEUE)
    public void onIncidentDeclared(Map<String, Object> message) {
        LOG.info("Message reçu sur {} : {}", INCIDENTS_QUEUE, message.get("eventType"));
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = message.containsKey("payload")
            ? (Map<String, Object>) message.get("payload")
            : message;

        IncidentDeclareRequest req = new IncidentDeclareRequest(
            toLong(payload.get("bienId")),
            toLong(payload.get("bailId")),
            toLong(payload.get("locataireId")),
            String.valueOf(payload.get("categorie")),
            payload.get("gravite") == null ? null : String.valueOf(payload.get("gravite")),
            String.valueOf(payload.get("description"))
        );
        incidentService.declarer(req, "async-queue");
    }

    private Long toLong(Object val) {
        return val instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(val));
    }
}
