package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.maintenanceservice.MaintenanceServiceApplication;
import com.immogest.ms.maintenanceservice.config.SecurityConfig;
import com.immogest.ms.maintenanceservice.controller.DiagnosticController;
import com.immogest.ms.maintenanceservice.dto.DiagnosticDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticEligibilityDto;
import com.immogest.ms.maintenanceservice.dto.DiagnosticRequest;
import com.immogest.ms.maintenanceservice.entity.AlerteDiagnostic;
import com.immogest.ms.maintenanceservice.event.MaintenanceEventPublisher;
import com.immogest.ms.maintenanceservice.repository.AlerteDiagnosticRepository;
import com.immogest.ms.maintenanceservice.service.DiagnosticService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
@DisplayName("F-17 : Alertes de devis eleves et echeance des diagnostics")
class F17Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Diagnostics")
    class BusinessLogic {

        @Mock
        private AlerteDiagnosticRepository repository;

        @Mock
        private MaintenanceEventPublisher eventPublisher;

        @InjectMocks
        private DiagnosticService service;

        @Test
        @DisplayName("Enregistrement d'un diagnostic valide -> Normalise type en majuscules et bloquant=true")
        void enregistrer_shouldSaveDiagnostic() {
            when(repository.save(any(AlerteDiagnostic.class))).thenAnswer(inv -> {
                AlerteDiagnostic d = inv.getArgument(0);
                d.setId(1L);
                return d;
            });

            DiagnosticDto dto = service.enregistrer(
                new DiagnosticRequest(10L, "gaz", LocalDate.now().plusYears(2), null)
            );

            assertEquals("GAZ", dto.typeDiagnostic());
            assertTrue(dto.bloquantLocation());
            assertFalse(dto.expire());
        }

        @Test
        @DisplayName("Scan des diagnostics expires -> Publie DiagnosticExpire et marque alerteEnvoyee=true")
        void scanAndAlertExpired_shouldPublishEventsAndFlagSent() {
            AlerteDiagnostic expired = new AlerteDiagnostic();
            expired.setId(3L);
            expired.setBienId(10L);
            expired.setTypeDiagnostic("ELECTRICITE");
            expired.setDateExpiration(LocalDate.now().minusDays(2));
            expired.setBloquantLocation(true);
            expired.setAlerteEnvoyee(false);

            when(repository.findByDateExpirationBeforeAndAlerteEnvoyeeFalse(any(LocalDate.class)))
                .thenReturn(List.of(expired));
            when(repository.save(any(AlerteDiagnostic.class))).thenAnswer(inv -> inv.getArgument(0));

            int count = service.scanAndAlertExpired();

            assertEquals(1, count);
            assertTrue(expired.getAlerteEnvoyee());
            verify(eventPublisher).publishDiagnosticExpire(10L, "ELECTRICITE", expired.getDateExpiration());
        }
    }

    @Nested
    @WebMvcTest(DiagnosticController.class)
    @ContextConfiguration(classes = MaintenanceServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-17")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private DiagnosticService service;

        @Test
        @DisplayName("POST /diagnostics en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void locataire_cannotCreateDiagnostic() throws Exception {
            mockMvc.perform(post("/api/v1/maintenance/diagnostics")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"bienId\":10,\"typeDiagnostic\":\"GAZ\",\"dateExpiration\":\"2027-01-01\"}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GESTIONNAIRE : POST /diagnostics -> Creation autorisee (201 Created)")
        void gestionnaire_canCreateDiagnostic() throws Exception {
            when(service.enregistrer(any())).thenReturn(
                new DiagnosticDto(1L, 10L, "GAZ", LocalDate.now().plusYears(1), true, false, false, LocalDateTime.now())
            );

            mockMvc.perform(post("/api/v1/maintenance/diagnostics")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"bienId\":10,\"typeDiagnostic\":\"GAZ\",\"dateExpiration\":\"2027-01-01\"}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("GET /diagnostics/biens/{id}/eligibility avec JWT -> Reponse 200 OK pour controle E1")
        void authenticated_canCheckEligibility() throws Exception {
            when(service.verifierEligibiliteLocation(10L))
                .thenReturn(new DiagnosticEligibilityDto(10L, true, List.of()));

            mockMvc.perform(get("/api/v1/maintenance/diagnostics/biens/10/eligibility")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
