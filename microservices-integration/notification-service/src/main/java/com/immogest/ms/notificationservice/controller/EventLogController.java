package com.immogest.ms.notificationservice.controller;

import com.immogest.ms.notificationservice.dto.EventLogDto;
import com.immogest.ms.notificationservice.service.EventProcessingService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications/events")
public class EventLogController {

    private final EventProcessingService eventProcessingService;

    public EventLogController(EventProcessingService eventProcessingService) {
        this.eventProcessingService = eventProcessingService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTIONNAIRE', 'COMPTABLE')")
    public ResponseEntity<List<EventLogDto>> listEvents(
        @RequestParam(value = "correlationId", required = false) String correlationId,
        @RequestParam(value = "eventType", required = false) String eventType
    ) {
        return ResponseEntity.ok(eventProcessingService.listEvents(correlationId, eventType));
    }
}
