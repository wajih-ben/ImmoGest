package com.immogest.ms.notificationservice.dto;

import com.immogest.ms.notificationservice.document.EventLogDocument;
import java.time.Instant;
import java.util.Map;

public record EventLogDto(
    String id,
    String correlationId,
    String sourceService,
    String eventType,
    Map<String, Object> payload,
    Instant receivedAt
) {
    public static EventLogDto fromDocument(EventLogDocument doc) {
        return new EventLogDto(
            doc.getId(),
            doc.getCorrelationId(),
            doc.getSourceService(),
            doc.getEventType(),
            doc.getPayload(),
            doc.getReceivedAt()
        );
    }
}
