package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.incidentservice.IncidentServiceApplication;
import com.immogest.ms.incidentservice.config.SecurityConfig;
import com.immogest.ms.incidentservice.controller.IncidentController;
import com.immogest.ms.incidentservice.dto.IncidentDeclareRequest;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.event.IncidentDeclarationListener;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
import com.immogest.ms.incidentservice.service.IncidentService;
import java.time.LocalDateTime;
import java.util.Map;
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
@DisplayName("F-19 : Reception asynchrone des declarations d'incidents")
class F19Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier & Queue asynchrone")
    class BusinessLogic {

        @Mock
        private IncidentRepository incidentRepository;

        @Mock
        private HistoriqueIncidentRepository historiqueRepository;

        @InjectMocks
        private IncidentService incidentService;

        @Test
        @DisplayName("Declaration incident standard -> Statut initial DECLARE, gravite NORMALE et trace historique")
        void declarerStandard_shouldSetDeclareAndHistorique() {
            when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> {
                Incident i = inv.getArgument(0);
                i.setId(1L);
                return i;
            });

            IncidentDto dto = incidentService.declarer(
                new IncidentDeclareRequest(10L, 42L, 88L, "PLOMBERIE", null, "Robinet qui goutte"),
                "locataire-88"
            );

            assertEquals("DECLARE", dto.statut());
            assertEquals("NORMALE", dto.gravite());
            assertTrue(dto.reference().startsWith("INC-"));
            verify(historiqueRepository).save(any(HistoriqueIncident.class));
        }

        @Test
        @DisplayName("Declaration categorie critique (FUITE_GAZ) -> Classement automatique en gravite GRAVE")
        void declarerCritique_shouldAutoClassifyAsGrave() {
            when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> {
                Incident i = inv.getArgument(0);
                i.setId(2L);
                return i;
            });

            IncidentDto dto = incidentService.declarer(
                new IncidentDeclareRequest(10L, 42L, 88L, "FUITE_GAZ", null, "Odeur de gaz cuisine"),
                "locataire-88"
            );

            assertEquals("GRAVE", dto.gravite());
            assertEquals("DECLARE", dto.statut());
        }

        @Test
        @DisplayName("Reception message asynchrone sur immogest.incidents.queue -> Declenche creation incident")
        void asyncQueueListener_shouldCreateIncidentFromEnvelope() {
            IncidentService mockService = mock(IncidentService.class);
            IncidentDeclarationListener listener = new IncidentDeclarationListener(mockService);

            Map<String, Object> envelope = Map.of(
                "eventType", "IncidentDeclare",
                "payload", Map.of(
                    "bienId", 10,
                    "bailId", 42,
                    "locataireId", 88,
                    "categorie", "DEGAT_EAUX",
                    "description", "Fuite plafond"
                )
            );

            listener.onIncidentDeclared(envelope);

            verify(mockService).declarer(any(IncidentDeclareRequest.class), eq("async-queue"));
        }
    }

    @Nested
    @WebMvcTest(IncidentController.class)
    @ContextConfiguration(classes = IncidentServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-19")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private IncidentService service;

        private static final String VALID_BODY = """
            {"bienId":10,"bailId":42,"locataireId":88,"categorie":"PLOMBERIE","description":"Fuite"}
            """;

        @Test
        @DisplayName("POST /incidents sans jeton JWT -> Refuse (401 Unauthorized)")
        void unauthenticated_shouldReturn401() throws Exception {
            mockMvc.perform(post("/api/v1/incidents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_BODY))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("LOCATAIRE : POST /incidents -> Declaration autorisee (201 Created)")
        void locataire_canDeclareIncident() throws Exception {
            when(service.declarer(any(), any())).thenReturn(
                new IncidentDto(1L, "INC-1234", 10L, 42L, 88L, null, "PLOMBERIE", "NORMALE", "DECLARE", "Fuite", false, LocalDateTime.now(), null)
            );

            mockMvc.perform(post("/api/v1/incidents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_BODY)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("COMPTABLE : POST /incidents -> Refuse (403 Forbidden)")
        void comptable_cannotDeclareIncident() throws Exception {
            mockMvc.perform(post("/api/v1/incidents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_BODY)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_COMPTABLE"))))
                .andExpect(status().isForbidden());
        }
    }
}
