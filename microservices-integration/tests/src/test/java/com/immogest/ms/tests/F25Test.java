package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.notificationservice.NotificationServiceApplication;
import com.immogest.ms.notificationservice.channel.EmailSender;
import com.immogest.ms.notificationservice.config.SecurityConfig;
import com.immogest.ms.notificationservice.controller.NotificationController;
import com.immogest.ms.notificationservice.document.NotificationDocument;
import com.immogest.ms.notificationservice.dto.NotificationDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.exception.BusinessException;
import com.immogest.ms.notificationservice.exception.ResourceNotFoundException;
import com.immogest.ms.notificationservice.repository.NotificationRepository;
import com.immogest.ms.notificationservice.service.NotificationService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-25 : Notifications multi-canaux (Email Resend, SMS, WebSocket) & MongoDB")
class F25Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Notifications & Canaux")
    class BusinessLogic {

        @Mock
        private NotificationRepository notificationRepository;

        @Mock
        private EmailSender emailSender;

        @InjectMocks
        private NotificationService notificationService;

        @Test
        @DisplayName("Envoi EMAIL via Resend reussi -> Persiste dans MongoDB avec statutEnvoi=ENVOYE et lu=false")
        void envoyerEmail_reussi() {
            when(emailSender.sendEmail("loc@test.ma", "Appel loyer", "Montant 4500 MAD")).thenReturn(true);
            when(notificationRepository.save(any(NotificationDocument.class))).thenAnswer(inv -> {
                NotificationDocument d = inv.getArgument(0);
                d.setId("notif-1");
                return d;
            });

            NotificationDto dto = notificationService.envoyerNotification(
                new NotificationRequest(30L, "LOCATAIRE", "EMAIL", "AppelLoyerEmis", "Appel loyer", "Montant 4500 MAD", "loc@test.ma")
            );

            assertEquals("ENVOYE", dto.statutEnvoi());
            assertFalse(dto.lu());
            assertEquals("EMAIL", dto.canal());
            verify(emailSender).sendEmail("loc@test.ma", "Appel loyer", "Montant 4500 MAD");
        }

        @Test
        @DisplayName("Echec Resend sur EMAIL -> Enregistre statutEnvoi=ECHEC sans faire planter le service")
        void envoyerEmail_echecNonBloquant() {
            when(emailSender.sendEmail(any(), any(), any())).thenReturn(false);
            when(notificationRepository.save(any(NotificationDocument.class))).thenAnswer(inv -> inv.getArgument(0));

            NotificationDto dto = notificationService.envoyerNotification(
                new NotificationRequest(30L, "LOCATAIRE", "EMAIL", "LoyerImpayeDetecte", "Relance", "Impaye", "bad@test.ma")
            );

            assertEquals("ECHEC", dto.statutEnvoi());
        }

        @Test
        @DisplayName("Canal SMS ou WEBSOCKET -> Persiste avec statutEnvoi=ENVOYE sans appel Resend")
        void envoyerSmsEtWebSocket() {
            when(notificationRepository.save(any(NotificationDocument.class))).thenAnswer(inv -> inv.getArgument(0));

            NotificationDto sms = notificationService.envoyerNotification(
                new NotificationRequest(30L, "LOCATAIRE", "SMS", "RappelVisite", "Visite", "Demain 10h", null)
            );
            NotificationDto ws = notificationService.envoyerNotification(
                new NotificationRequest(40L, "GESTIONNAIRE", "WEBSOCKET", "IncidentGraveDeclare", "Urgence", "Fuite gaz", null)
            );

            assertEquals("ENVOYE", sms.statutEnvoi());
            assertEquals("ENVOYE", ws.statutEnvoi());
            verify(emailSender, never()).sendEmail(any(), any(), any());
        }

        @Test
        @DisplayName("Canal inconnu -> Bloque (BusinessException) et marquerCommeLue sur ID inconnu -> 404")
        void canalInvalideEtMarquerCommeLue() {
            assertThrows(BusinessException.class, () -> notificationService.envoyerNotification(
                new NotificationRequest(30L, "LOCATAIRE", "PIGEON", "Test", "Titre", "Body", null)
            ));

            NotificationDocument doc = new NotificationDocument();
            doc.setId("n-10");
            doc.setLu(false);
            doc.setDateCreation(Instant.now());
            when(notificationRepository.findById("n-10")).thenReturn(Optional.of(doc));
            when(notificationRepository.findById("n-999")).thenReturn(Optional.empty());
            when(notificationRepository.save(any(NotificationDocument.class))).thenAnswer(inv -> inv.getArgument(0));

            assertTrue(notificationService.marquerCommeLue("n-10").lu());
            assertThrows(ResourceNotFoundException.class, () -> notificationService.marquerCommeLue("n-999"));
        }
    }

    @Nested
    @WebMvcTest(NotificationController.class)
    @ContextConfiguration(classes = NotificationServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC (Clerk JWT)")
    class RbacSecurity {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private NotificationService notificationService;

        @Test
        @DisplayName("GET /notifications sans jeton JWT -> Refuse (401 Unauthorized)")
        void lister_unauthenticated_401() throws Exception {
            mockMvc.perform(get("/api/v1/notifications?destinataireId=30"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("POST /notifications en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void envoyer_locataire_403() throws Exception {
            mockMvc.perform(post("/api/v1/notifications")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "destinataireId": 30,
                          "canal": "EMAIL",
                          "typeEvenement": "Test",
                          "titre": "Test",
                          "contenu": "Body"
                        }
                        """))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("POST /notifications en tant que GESTIONNAIRE -> Autorise (201 Created)")
        void envoyer_gestionnaire_201() throws Exception {
            when(notificationService.envoyerNotification(any()))
                .thenReturn(new NotificationDto("n1", 30L, "LOCATAIRE", "EMAIL", "Test", "Titre", "Body", false, "ENVOYE", Instant.now()));

            mockMvc.perform(post("/api/v1/notifications")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "destinataireId": 30,
                          "canal": "EMAIL",
                          "typeEvenement": "Test",
                          "titre": "Titre",
                          "contenu": "Body"
                        }
                        """))
                .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("GET /notifications et PATCH /lire en tant que LOCATAIRE -> Autorises (200 OK)")
        void consulterEtLire_locataire_200() throws Exception {
            when(notificationService.listNotifications(30L, false)).thenReturn(List.of());
            when(notificationService.marquerCommeLue("n1"))
                .thenReturn(new NotificationDto("n1", 30L, "LOCATAIRE", "WEBSOCKET", "Test", "Titre", "Body", true, "ENVOYE", Instant.now()));

            mockMvc.perform(get("/api/v1/notifications?destinataireId=30")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isOk());

            mockMvc.perform(patch("/api/v1/notifications/n1/lire")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
