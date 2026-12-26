package com.immogest.ms.notificationservice.event;

import com.immogest.ms.notificationservice.service.EventProcessingService;
import java.util.Map;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Ecoute asynchrone du topic immogest.events.topic (F-26).
 */
@Component
public class DomainEventListener {

    private final EventProcessingService eventProcessingService;

    public DomainEventListener(EventProcessingService eventProcessingService) {
        this.eventProcessingService = eventProcessingService;
    }

    @RabbitListener(queues = "immogest.events.topic")
    public void onDomainEvent(Map<String, Object> envelope) {
        eventProcessingService.processEvent(envelope);
    }
}
