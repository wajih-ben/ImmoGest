package com.immogest.ms.notificationservice.service;

import com.immogest.ms.notificationservice.document.EventLogDocument;
import com.immogest.ms.notificationservice.dto.EventLogDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.repository.EventLogRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EventProcessingService {

    private final EventLogRepository eventLogRepository;
    private final NotificationService notificationService;

    public EventProcessingService(
        EventLogRepository eventLogRepository,
        NotificationService notificationService
    ) {
        this.eventLogRepository = eventLogRepository;
        this.notificationService = notificationService;
    }

    /**
     * Journalise l'evenement recu dans MongoDB (event_logs) et declenche la notification metier associee (F-26).
     */
    @SuppressWarnings("unchecked")
    public EventLogDto processEvent(Map<String, Object> envelope) {
        String eventType = stringOrDefault(envelope.get("eventType"), "UnknownEvent");
        String correlationId = stringOrDefault(envelope.get("correlationId"), UUID.randomUUID().toString());
        String sourceService = stringOrDefault(envelope.get("sourceService"), inferSourceService(eventType));
        Map<String, Object> payload = envelope.get("payload") instanceof Map<?, ?> map
            ? (Map<String, Object>) map
            : Map.of();

        EventLogDocument log = new EventLogDocument();
        log.setCorrelationId(correlationId);
        log.setSourceService(sourceService);
        log.setEventType(eventType);
        log.setPayload(payload);
        log.setReceivedAt(Instant.now());

        EventLogDocument saved = eventLogRepository.save(log);
        dispatchNotification(eventType, payload);
        return EventLogDto.fromDocument(saved);
    }

    public List<EventLogDto> listEvents(String correlationId, String eventType) {
        List<EventLogDocument> docs;
        if (correlationId != null && !correlationId.isBlank()) {
            docs = eventLogRepository.findByCorrelationIdOrderByReceivedAtDesc(correlationId);
        } else if (eventType != null && !eventType.isBlank()) {
            docs = eventLogRepository.findByEventTypeOrderByReceivedAtDesc(eventType);
        } else {
            docs = eventLogRepository.findAll();
        }
        return docs.stream().map(EventLogDto::fromDocument).toList();
    }

    private void dispatchNotification(String eventType, Map<String, Object> payload) {
        switch (eventType) {
            case "AppelLoyerEmis" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("locataireId"), 0L),
                "LOCATAIRE",
                "WEBSOCKET",
                eventType,
                "Nouvel appel de loyer",
                "Un appel de loyer a ete emis (montant: " + payload.getOrDefault("montantTotal", "") + ")",
                null
            ));
            case "PaiementRecu" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("bailId"), 0L),
                "LOCATAIRE",
                "WEBSOCKET",
                eventType,
                "Paiement enregistre",
                "Votre paiement de " + payload.getOrDefault("montant", "") + " MAD a ete enregistre",
                null
            ));
            case "LoyerImpayeDetecte" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("bailId"), 0L),
                "GESTIONNAIRE",
                "WEBSOCKET",
                eventType,
                "Loyer impaye detecte",
                "Statut garantie: " + payload.getOrDefault("statutGarantie", "EN_ATTENTE_GARANTIE"),
                null
            ));
            case "ReversementEffectue" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("proprietaireId"), 0L),
                "PROPRIETAIRE",
                "WEBSOCKET",
                eventType,
                "Reversement effectue",
                "Versement net de " + payload.getOrDefault("montantNet", "") + " MAD effectue",
                null
            ));
            case "IncidentGraveDeclare" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("bienId"), 0L),
                "GESTIONNAIRE",
                "WEBSOCKET",
                eventType,
                "Alerte incident grave (RM-05)",
                "Incident critique (" + payload.getOrDefault("categorie", "GRAVE") + ") sur le bien #" + payload.getOrDefault("bienId", ""),
                null
            ));
            case "DiagnosticExpire" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("bienId"), 0L),
                "GESTIONNAIRE",
                "WEBSOCKET",
                eventType,
                "Diagnostic expire (RM-04)",
                "Diagnostic " + payload.getOrDefault("typeDiagnostic", "") + " expire sur le bien #" + payload.getOrDefault("bienId", ""),
                null
            ));
            case "DevisEleveSoumis" -> notificationService.envoyerNotification(new NotificationRequest(
                longOrDefault(payload.get("bienId"), 0L),
                "PROPRIETAIRE",
                "WEBSOCKET",
                eventType,
                "Validation devis > 5000 MAD requise",
                "Un devis eleve attend votre validation",
                null
            ));
            default -> {
                // Evenement journalise dans event_logs sans notification ciblee
            }
        }
    }

    private String inferSourceService(String eventType) {
        return switch (eventType) {
            case "AppelLoyerEmis", "PaiementRecu", "LoyerImpayeDetecte", "ReversementEffectue" -> "rent-service";
            case "IncidentGraveDeclare" -> "incident-service";
            case "DiagnosticExpire", "DevisEleveSoumis" -> "maintenance-service";
            default -> "immogest-platform";
        };
    }

    private String stringOrDefault(Object val, String def) {
        return val != null && !String.valueOf(val).isBlank() ? String.valueOf(val) : def;
    }

    private Long longOrDefault(Object val, Long def) {
        if (val instanceof Number num) {
            return num.longValue();
        }
        if (val != null) {
            try {
                return Long.parseLong(String.valueOf(val));
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }
}
