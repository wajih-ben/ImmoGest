package com.immogest.ms.notificationservice.service;

import com.immogest.ms.notificationservice.document.EventLogDocument;
import com.immogest.ms.notificationservice.dto.EventLogDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.repository.EventLogRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EventProcessingService {

    private final EventLogRepository eventLogRepository;
    private final NotificationService notificationService;
    private final String alertEmail;

    public EventProcessingService(
        EventLogRepository eventLogRepository,
        NotificationService notificationService
    ) {
        this(eventLogRepository, notificationService, "");
    }

    @Autowired
    public EventProcessingService(
        EventLogRepository eventLogRepository,
        NotificationService notificationService,
        @Value("${immogest.resend.alert-email:}") String alertEmail
    ) {
        this.eventLogRepository = eventLogRepository;
        this.notificationService = notificationService;
        this.alertEmail = alertEmail != null ? alertEmail.trim() : "";
    }

    /**
     * Journalise l'evenement recu dans MongoDB (event_logs) avec deduplication par eventId
     * et declenche la notification metier associee (F-26).
     */
    @SuppressWarnings("unchecked")
    public EventLogDto processEvent(Map<String, Object> envelope) {
        String eventId = stringOrNull(envelope.get("eventId"));
        String eventType = stringOrDefault(envelope.get("eventType"), "UnknownEvent");
        String correlationId = stringOrDefault(envelope.get("correlationId"), UUID.randomUUID().toString());
        String sourceService = stringOrDefault(envelope.get("sourceService"), inferSourceService(eventType));
        Map<String, Object> payload = envelope.get("payload") instanceof Map<?, ?> map
            ? (Map<String, Object>) map
            : Map.of();

        if (eventId != null && eventLogRepository.existsByEventId(eventId)) {
            return new EventLogDto(null, correlationId, sourceService, eventType, payload, Instant.now());
        }

        EventLogDocument log = new EventLogDocument();
        log.setEventId(eventId);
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
            case "AppelLoyerEmis" -> notifyUser(
                firstLong(payload, 0L, "locataireId", "destinataireId"),
                "LOCATAIRE", eventType, "Nouvel appel de loyer",
                "Un appel de loyer a ete emis (montant: " + payload.getOrDefault("montantTotal", "") + ")"
            );
            case "PaiementRecu", "QuittanceGeneree" -> notifyUser(
                firstLong(payload, 0L, "locataireId", "destinataireId", "bailId"),
                "LOCATAIRE", eventType, "Paiement enregistre",
                "Votre paiement de " + payload.getOrDefault("montant", "") + " MAD a ete enregistre"
            );
            case "LoyerImpayeDetecte", "RecouvrementOuvert" -> notifyUser(
                firstLong(payload, 0L, "gestionnaireId", "destinataireId", "bailId"),
                "GESTIONNAIRE", eventType, "Loyer impaye detecte",
                "Statut garantie: " + payload.getOrDefault("statutGarantie", "EN_ATTENTE_GARANTIE")
            );
            case "ReversementEffectue" -> notifyUser(
                firstLong(payload, 0L, "proprietaireId", "destinataireId"),
                "PROPRIETAIRE", eventType, "Reversement effectue",
                "Versement net de " + payload.getOrDefault("montantNet", "") + " MAD effectue"
            );
            case "IncidentGraveDeclare" -> {
                Long targetId = firstLong(payload, 0L, "gestionnaireId", "technicienId", "destinataireId", "bienId");
                String titre = "Alerte incident grave (RM-05)";
                String contenu = "Incident critique (" + payload.getOrDefault("categorie", "GRAVE")
                    + ") sur le bien #" + payload.getOrDefault("bienId", "");
                notifyUser(targetId, "GESTIONNAIRE", eventType, titre, contenu);
                String email = firstNonBlank(
                    stringOrNull(payload.get("emailGestionnaire")),
                    stringOrNull(payload.get("destinataireEmail")),
                    stringOrNull(payload.get("email")),
                    alertEmail
                );
                if (email != null && !email.isBlank()) {
                    notificationService.envoyerNotification(new NotificationRequest(
                        targetId, "GESTIONNAIRE", "EMAIL", eventType, titre, contenu, email
                    ));
                }
            }
            case "DiagnosticExpire" -> notifyUser(
                firstLong(payload, 0L, "gestionnaireId", "destinataireId", "bienId"),
                "GESTIONNAIRE", eventType, "Diagnostic expire (RM-04)",
                "Diagnostic " + payload.getOrDefault("typeDiagnostic", "") + " expire sur le bien #" + payload.getOrDefault("bienId", "")
            );
            case "DevisEleveSoumis" -> notifyUser(
                firstLong(payload, 0L, "proprietaireId", "destinataireId", "bienId"),
                "PROPRIETAIRE", eventType, "Validation devis > 5000 MAD requise",
                "Un devis eleve attend votre validation"
            );
            case "VisiteRappelJ1" -> notifyUser(
                firstLong(payload, 0L, "candidatId", "agentId", "destinataireId"),
                "LOCATAIRE", eventType, "Rappel de visite demain",
                "Votre visite est programmee demain"
            );
            case "OffreAttribuee", "OffreExpiree" -> notifyUser(
                firstLong(payload, 0L, "candidatId", "destinataireId"),
                "LOCATAIRE", eventType,
                "OffreAttribuee".equals(eventType) ? "Logement attribue" : "Offre de logement expiree",
                "Mise a jour sur votre candidature"
            );
            case "CandidatureForcee" -> notifyUser(
                firstLong(payload, 0L, "proprietaireId", "destinataireId"),
                "PROPRIETAIRE", eventType, "Forcage solvabilite (RM-02)",
                "Une candidature a ete forcee avec justification par le gestionnaire"
            );
            case "BailSigne", "LoyerRevise", "BailTermine" -> notifyUser(
                firstLong(payload, 0L, "locataireId", "proprietaireId", "destinataireId", "bailId"),
                "LOCATAIRE", eventType, "Mise a jour du bail",
                "Evenement bail : " + eventType
            );
            default -> {
                // Evenement journalise dans event_logs sans notification ciblee
            }
        }
    }

    private void notifyUser(Long userId, String role, String eventType, String title, String content) {
        notificationService.envoyerNotification(new NotificationRequest(
            userId, role, "WEBSOCKET", eventType, title, content, null
        ));
    }

    private String inferSourceService(String eventType) {
        return switch (eventType) {
            case "AppelLoyerEmis", "PaiementRecu", "LoyerImpayeDetecte", "ReversementEffectue", "QuittanceGeneree", "RecouvrementOuvert" -> "rent-service";
            case "IncidentGraveDeclare" -> "incident-service";
            case "DiagnosticExpire", "DevisEleveSoumis" -> "maintenance-service";
            case "VisiteRappelJ1", "OffreAttribuee", "OffreExpiree", "CandidatureForcee", "BailSigne", "LoyerRevise", "BailTermine" -> "core-business";
            default -> "immogest-platform";
        };
    }

    private String stringOrNull(Object val) {
        if (val == null) {
            return null;
        }
        String s = String.valueOf(val).trim();
        return s.isEmpty() ? null : s;
    }

    private String stringOrDefault(Object val, String def) {
        String s = stringOrNull(val);
        return s != null ? s : def;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private Long firstLong(Map<String, Object> payload, Long def, String... keys) {
        for (String key : keys) {
            Long parsed = parseLong(payload.get(key));
            if (parsed != null && parsed > 0) {
                return parsed;
            }
        }
        return def;
    }

    private Long parseLong(Object val) {
        if (val instanceof Number num) {
            return num.longValue();
        }
        if (val != null) {
            try {
                return Long.parseLong(String.valueOf(val));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
