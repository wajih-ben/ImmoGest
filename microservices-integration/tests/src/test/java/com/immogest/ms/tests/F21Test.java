package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.incidentservice.IncidentServiceApplication;
import com.immogest.ms.incidentservice.config.SecurityConfig;
import com.immogest.ms.incidentservice.controller.IncidentController;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.event.IncidentEventPublisher;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
import com.immogest.ms.incidentservice.service.IncidentService;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-21 : Priorisation des incidents")
class F21Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("File prioritaire")
    class BusinessLogic {

        @Mock
        private IncidentRepository incidentRepository;

        @Mock
        private HistoriqueIncidentRepository historiqueRepository;

        @Mock
        private IncidentEventPublisher eventPublisher;

        @InjectMocks
        private IncidentService service;

        @Test
        @DisplayName("Liste prioritaire -> Retourne les incidents GRAVE en premier avant les NORMALE")
        void listPrioritaires_shouldReturnOrderedByPriority() {
            Incident grave = new Incident();
            grave.setId(2L);
            grave.setReference("INC-GRAVE");
            grave.setBienId(10L);
            grave.setBailId(1L);
            grave.setLocataireId(1L);
            grave.setCategorie("FUITE_GAZ");
            grave.setGravite("GRAVE");
            grave.setStatut("DECLARE");
            grave.setDescription("Fuite gaz");

            Incident normal = new Incident();
            normal.setId(1L);
            normal.setReference("INC-NORM");
            normal.setBienId(11L);
            normal.setBailId(2L);
            normal.setLocataireId(2L);
            normal.setCategorie("AUTRE");
            normal.setGravite("NORMALE");
            normal.setStatut("QUALIFIE");
            normal.setDescription("Poignee");

            when(incidentRepository.findActivePrioritaires()).thenReturn(List.of(grave, normal));

            List<IncidentDto> result = service.listPrioritaires();

            assertEquals(2, result.size());
            assertEquals("GRAVE", result.get(0).gravite());
            assertEquals("NORMALE", result.get(1).gravite());
        }
    }

    @Nested
    @WebMvcTest(IncidentController.class)
    @ContextConfiguration(classes = IncidentServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-21")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private IncidentService service;

        @Test
        @DisplayName("GET /incidents/prioritaires en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void locataire_cannotViewAgencyPriorityQueue() throws Exception {
            mockMvc.perform(get("/api/v1/incidents/prioritaires")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("TECHNICIEN et GESTIONNAIRE : GET /incidents/prioritaires -> Autorise (200 OK)")
        void technicienAndGestionnaire_canViewPriorityQueue() throws Exception {
            when(service.listPrioritaires()).thenReturn(List.of(
                new IncidentDto(1L, "INC-1", 10L, 1L, 1L, null, "FUITE_GAZ", "GRAVE", "DECLARE", "Gaz", true, LocalDateTime.now(), null)
            ));

            mockMvc.perform(get("/api/v1/incidents/prioritaires")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIEN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gravite").value("GRAVE"));

            mockMvc.perform(get("/api/v1/incidents/prioritaires")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
