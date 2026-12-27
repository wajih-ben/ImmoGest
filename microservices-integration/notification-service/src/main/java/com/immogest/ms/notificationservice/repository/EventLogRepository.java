package com.immogest.ms.notificationservice.repository;

import com.immogest.ms.notificationservice.document.EventLogDocument;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EventLogRepository extends MongoRepository<EventLogDocument, String> {

    boolean existsByEventId(String eventId);

    List<EventLogDocument> findByCorrelationIdOrderByReceivedAtDesc(String correlationId);

    List<EventLogDocument> findByEventTypeOrderByReceivedAtDesc(String eventType);
}
