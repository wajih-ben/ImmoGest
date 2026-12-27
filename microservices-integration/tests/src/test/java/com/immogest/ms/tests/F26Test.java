package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.notificationservice.NotificationServiceApplication;
import com.immogest.ms.notificationservice.config.SecurityConfig;
import com.immogest.ms.notificationservice.controller.EventLogController;
import com.immogest.ms.notificationservice.document.EventLogDocument;
import com.immogest.ms.notificationservice.dto.EventLogDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.event.DomainEventListener;
import com.immogest.ms.notificationservice.repository.EventLogRepository;
import com.immogest.ms.notificationservice.service.EventProcessingService;
import com.immogest.ms.notificationservice.service.NotificationService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-26 : Ecoute asynchrone RabbitMQ & journal event_logs MongoDB")
class F26Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Evenements & Journalisation")
    class BusinessLogic {

        @Mock
        private EventLogRepository eventLogRepository;

        @Mock
        private NotificationService notificationService;

        @InjectMocks
        private EventProcessingService eventProcessingService;

        @Test
        @DisplayName("Reception IncidentGraveDeclare -> Journalise dans event_logs et notifie le GESTIONNAIRE")
        void processIncidentGrave_logsAndNotifies() {
            when(eventLogRepository.save(any(EventLogDocument.class))).thenAnswer(inv -> {
                EventLogDocument d = inv.getArgument(0);
                d.setId("evt-1");
                return d;
            });

            Map<String, Object> envelope = Map.of(
                "eventType", "IncidentGraveDeclare",
                "correlationId", "corr-123",
                "payload", Map.of("incidentId", 5L, "bienId", 20L, "categorie", "FUITE_GAZ")
            );

            EventLogDto dto = eventProcessingService.processEvent(envelope);

            assertEquals("IncidentGraveDeclare", dto.eventType());
            assertEquals("incident-service", dto.sourceService());
            assertEquals("corr-123", dto.correlationId());

            ArgumentCaptor<NotificationRequest> captor = ArgumentCaptor.forClass(NotificationRequest.class);
            verify(notificationService).envoyerNotification(captor.capture());
            assertEquals("GESTIONNAIRE", captor.getValue().role());
            assertEquals("IncidentGraveDeclare", captor.getValue().typeEvenement());
        }

        @Test
        @DisplayName("Reception AppelLoyerEmis -> Journalise sourceService=rent-service et notifie LOCATAIRE")
        void processAppelLoyerEmis_notifiesLocataire() {
            when(eventLogRepository.save(any(EventLogDocument.class))).thenAnswer(inv -> inv.getArgument(0));

            Map<String, Object> envelope = Map.of(
                "eventType", "AppelLoyerEmis",
                "correlationId", "corr-456",
                "payload", Map.of("appelLoyerId", 10L, "locataireId", 30L, "montantTotal", 4800.00)
            );

            EventLogDto dto = eventProcessingService.processEvent(envelope);

            assertEquals("rent-service", dto.sourceService());
            ArgumentCaptor<NotificationRequest> captor = ArgumentCaptor.forClass(NotificationRequest.class);
            verify(notificationService).envoyerNotification(captor.capture());
            assertEquals(30L, captor.getValue().destinataireId());
            assertEquals("LOCATAIRE", captor.getValue().role());
        }

        @Test
        @DisplayName("Listener RabbitMQ immogest.events.topic -> Delegue au EventProcessingService")
        void rabbitListener_delegatesToService() {
            EventProcessingService mockService = mock(EventProcessingService.class);
            DomainEventListener listener = new DomainEventListener(mockService);

            Map<String, Object> msg = Map.of("eventType", "PaiementRecu", "payload", Map.of("bailId", 10L));
            listener.onDomainEvent(msg);

            verify(mockService).processEvent(msg);
        }

        @Test
        @DisplayName("RM-05 IncidentGraveDeclare avec emailGestionnaire -> Envoie WebSocket ET Email Resend")
        void processIncidentGraveWithEmail_sendsWebSocketAndEmail() {
            when(eventLogRepository.save(any(EventLogDocument.class))).thenAnswer(inv -> inv.getArgument(0));

            Map<String, Object> envelope = Map.of(
                "eventType", "IncidentGraveDeclare",
                "correlationId", "corr-rm05",
                "payload", Map.of(
                    "incidentId", 9L,
                    "bienId", 20L,
                    "categorie", "FUITE_GAZ",
                    "emailGestionnaire", "gestion@immogest.ma"
                )
            );

            eventProcessingService.processEvent(envelope);

            ArgumentCaptor<NotificationRequest> captor = ArgumentCaptor.forClass(NotificationRequest.class);
            verify(notificationService, times(2)).envoyerNotification(captor.capture());
            assertTrue(captor.getAllValues().stream().anyMatch(r -> "WEBSOCKET".equals(r.canal())));
            assertTrue(captor.getAllValues().stream().anyMatch(r ->
                "EMAIL".equals(r.canal()) && "gestion@immogest.ma".equals(r.destinataireEmail())));
        }
    }

    @Nested
    @WebMvcTest(EventLogController.class)
    @ContextConfiguration(classes = NotificationServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC (Clerk JWT)")
    class RbacSecurity {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private EventProcessingService eventProcessingService;

        @Test
        @DisplayName("GET /notifications/events sans jeton JWT -> Refuse (401 Unauthorized)")
        void listEvents_unauthenticated_401() throws Exception {
            mockMvc.perform(get("/api/v1/notifications/events"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("GET /notifications/events en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void listEvents_locataire_403() throws Exception {
            mockMvc.perform(get("/api/v1/notifications/events")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /notifications/events en tant que GESTIONNAIRE -> Autorise (200 OK)")
        void listEvents_gestionnaire_200() throws Exception {
            when(eventProcessingService.listEvents("corr-123", null))
                .thenReturn(List.of(new EventLogDto("e1", "corr-123", "rent-service", "AppelLoyerEmis", Map.of(), Instant.now())));

            mockMvc.perform(get("/api/v1/notifications/events?correlationId=corr-123")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
