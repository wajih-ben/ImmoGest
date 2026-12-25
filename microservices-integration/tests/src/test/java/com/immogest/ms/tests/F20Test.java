package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.incidentservice.IncidentServiceApplication;
import com.immogest.ms.incidentservice.config.SecurityConfig;
import com.immogest.ms.incidentservice.controller.IncidentController;
import com.immogest.ms.incidentservice.dto.*;
import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.exception.BusinessException;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
import com.immogest.ms.incidentservice.service.IncidentService;
import java.time.LocalDateTime;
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
@DisplayName("F-20 : Cycle de vie des incidents")
class F20Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Transitions strictes & Historique")
    class BusinessLogic {

        @Mock
        private IncidentRepository incidentRepository;

        @Mock
        private HistoriqueIncidentRepository historiqueRepository;

        @InjectMocks
        private IncidentService service;

        @Test
        @DisplayName("Cycle complet DECLARE -> QUALIFIE -> AFFECTE -> RESOLU -> CLOTURE -> Reussit avec dateCloture et historique")
        void fullLifecycle_shouldSucceedInStrictOrder() {
            Incident inc = buildIncident(1L, "DECLARE");
            when(incidentRepository.findById(1L)).thenReturn(Optional.of(inc));
            when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));

            assertEquals("QUALIFIE", service.qualifier(1L, new QualificationIncidentRequest("GRAVE", "Verifie"), "gest-1").statut());
            assertEquals("AFFECTE", service.affecter(1L, new AffectationIncidentRequest(7L, "Technicien envoye"), "gest-1").statut());
            assertEquals(7L, inc.getTechnicienId());
            assertEquals("RESOLU", service.resoudre(1L, new TransitionIncidentRequest("Repare"), "tech-7").statut());
            IncidentDto closed = service.cloturer(1L, new TransitionIncidentRequest("Confirme"), "gest-1");

            assertEquals("CLOTURE", closed.statut());
            assertNotNull(closed.dateCloture());
            verify(historiqueRepository, times(4)).save(any(HistoriqueIncident.class));
        }

        @Test
        @DisplayName("Saut d'etape interdit (DECLARE directement vers CLOTURE) -> Bloque (BusinessException)")
        void skipStep_shouldBeRejected() {
            Incident inc = buildIncident(1L, "DECLARE");
            when(incidentRepository.findById(1L)).thenReturn(Optional.of(inc));

            assertThrows(BusinessException.class, () -> service.cloturer(1L, null, "gest-1"));
        }

        @Test
        @DisplayName("Affectation sans technicienId -> Bloque (BusinessException)")
        void affecterWithoutTechnician_shouldBeRejected() {
            assertThrows(BusinessException.class, () -> service.affecter(1L, new AffectationIncidentRequest(null, null), "gest-1"));
        }

        @Test
        @DisplayName("Modification d'un incident deja CLOTURE -> Bloque (BusinessException)")
        void closedIncident_cannotTransitionAgain() {
            Incident inc = buildIncident(1L, "CLOTURE");
            when(incidentRepository.findById(1L)).thenReturn(Optional.of(inc));

            assertThrows(BusinessException.class, () -> service.resoudre(1L, null, "tech-7"));
        }

        private Incident buildIncident(Long id, String statut) {
            Incident i = new Incident();
            i.setId(id);
            i.setReference("INC-1");
            i.setBienId(10L);
            i.setBailId(42L);
            i.setLocataireId(88L);
            i.setCategorie("PLOMBERIE");
            i.setGravite("NORMALE");
            i.setStatut(statut);
            i.setDescription("Fuite");
            return i;
        }
    }

    @Nested
    @WebMvcTest(IncidentController.class)
    @ContextConfiguration(classes = IncidentServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-20")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private IncidentService service;

        @Test
        @DisplayName("LOCATAIRE : PATCH /incidents/{id}/qualifier ou /affecter -> Refuse (403 Forbidden)")
        void locataire_cannotQualifyOrAssign() throws Exception {
            mockMvc.perform(patch("/api/v1/incidents/1/qualifier")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());

            mockMvc.perform(patch("/api/v1/incidents/1/affecter")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"technicienId\":7}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("TECHNICIEN : PATCH /incidents/{id}/resoudre -> Autorise (200 OK)")
        void technicien_canResolveIncident() throws Exception {
            when(service.resoudre(eq(1L), any(), any())).thenReturn(
                new IncidentDto(1L, "INC-1", 10L, 42L, 88L, 7L, "PLOMBERIE", "NORMALE", "RESOLU", "Fuite", false, LocalDateTime.now(), null)
            );

            mockMvc.perform(patch("/api/v1/incidents/1/resoudre")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIEN"))))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GESTIONNAIRE : PATCH /incidents/{id}/affecter -> Autorise (200 OK)")
        void gestionnaire_canAssignTechnician() throws Exception {
            when(service.affecter(eq(1L), any(), any())).thenReturn(
                new IncidentDto(1L, "INC-1", 10L, 42L, 88L, 7L, "PLOMBERIE", "NORMALE", "AFFECTE", "Fuite", false, LocalDateTime.now(), null)
            );

            mockMvc.perform(patch("/api/v1/incidents/1/affecter")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"technicienId\":7}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
