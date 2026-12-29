package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.incidentservice.IncidentServiceApplication;
import com.immogest.ms.incidentservice.config.SecurityConfig;
import com.immogest.ms.incidentservice.controller.IncidentTriageController;
import com.immogest.ms.incidentservice.dto.IncidentTriageRequest;
import com.immogest.ms.incidentservice.dto.IncidentTriageSuggestion;
import com.immogest.ms.incidentservice.service.IncidentTriageAiService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-21-IA : Triage et pre-diagnostic IA des incidents (RM-05)")
class F21TriageAiTest {

    @Nested
    @DisplayName("Logique metier et repli deterministe")
    class BusinessLogic {

        @Test
        @DisplayName("Triage IA via OpenAI -> Retourne gravite CRITIQUE, categorie FUITE_GAZ et alerte RM-05")
        void openAiTriage_shouldParseJsonAndAlignRm05() {
            IncidentTriageAiService service = new IncidentTriageAiService(
                "sk-test-valid",
                "https://api.openai.com/v1",
                "gpt-4o-mini",
                (url, key, payload) -> new IncidentTriageAiService.ApiResponse(200, """
                    {"choices":[{"message":{"content":"{\\"gravite\\":\\"CRITIQUE\\",\\"categorie\\":\\"FUITE_GAZ\\",\\"consignesSecurite\\":\\"Coupez le gaz et aerez.\\",\\"preDiagnostic\\":\\"Fuite probable sur raccord chaudiere.\\"}"}}]}
                    """)
            );

            IncidentTriageSuggestion suggestion = service.analyze(
                new IncidentTriageRequest("Forte odeur de gaz pres de la chaudiere", null)
            );

            assertEquals("openai", suggestion.source());
            assertEquals("CRITIQUE", suggestion.gravite());
            assertEquals("GRAVE", suggestion.graviteRm05());
            assertEquals("FUITE_GAZ", suggestion.categorie());
            assertTrue(suggestion.rm05AlerteGrave());
            assertFalse(suggestion.consignesSecurite().isBlank());
        }

        @Test
        @DisplayName("Repli deterministe sans cle OpenAI -> Classe fuite gaz en CRITIQUE/GRAVE et degat des eaux en HAUTE/GRAVE")
        void fallbackTriage_shouldClassifyCriticalAndHighIncidents() {
            IncidentTriageAiService service = new IncidentTriageAiService(
                "",
                "https://api.openai.com/v1",
                "gpt-4o-mini",
                (url, key, payload) -> fail("Transport must not be called without API key")
            );

            IncidentTriageSuggestion gas = service.analyze(
                new IncidentTriageRequest("Odeur de gaz dans la cuisine", null)
            );
            assertEquals("fallback", gas.source());
            assertEquals("CRITIQUE", gas.gravite());
            assertEquals("GRAVE", gas.graviteRm05());
            assertEquals("FUITE_GAZ", gas.categorie());
            assertTrue(gas.rm05AlerteGrave());

            IncidentTriageSuggestion water = service.analyze(
                new IncidentTriageRequest("Inondation et plafond qui coule dans le salon", null)
            );
            assertEquals("fallback", water.source());
            assertEquals("HAUTE", water.gravite());
            assertEquals("GRAVE", water.graviteRm05());
            assertEquals("DEGAT_EAUX", water.categorie());
            assertTrue(water.rm05AlerteGrave());

            IncidentTriageSuggestion minor = service.analyze(
                new IncidentTriageRequest("Siphon du lavabo legerement bouche", null)
            );
            assertEquals("fallback", minor.source());
            assertEquals("NORMALE", minor.gravite());
            assertEquals("NORMALE", minor.graviteRm05());
            assertFalse(minor.rm05AlerteGrave());

            IncidentTriageSuggestion burntMeter = service.analyze(
                new IncidentTriageRequest("Odeur de brûlé au niveau du compteur", null)
            );
            assertEquals("fallback", burntMeter.source());
            assertEquals("CRITIQUE", burntMeter.gravite());
            assertEquals("GRAVE", burntMeter.graviteRm05());
            assertEquals("PANNE_ELEC", burntMeter.categorie());
            assertTrue(burntMeter.rm05AlerteGrave());
        }

        @Test
        @DisplayName("OpenAI indisponible (HTTP 500) -> Bascule proprement sur le repli deterministe")
        void openAiFailure_shouldGracefullyFallback() {
            IncidentTriageAiService service = new IncidentTriageAiService(
                "sk-test-valid",
                "https://api.openai.com/v1",
                "gpt-4o-mini",
                (url, key, payload) -> new IncidentTriageAiService.ApiResponse(500, "Server error")
            );

            IncidentTriageSuggestion elec = service.analyze(
                new IncidentTriageRequest("Etincelles au tableau electrique", null)
            );
            assertEquals("fallback", elec.source());
            assertEquals("CRITIQUE", elec.gravite());
            assertEquals("GRAVE", elec.graviteRm05());
            assertEquals("PANNE_ELEC", elec.categorie());
            assertTrue(elec.rm05AlerteGrave());
        }
    }

    @Nested
    @WebMvcTest(IncidentTriageController.class)
    @ContextConfiguration(classes = IncidentServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC et validation REST F-21-IA")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private IncidentTriageAiService triageAiService;

        @Test
        @DisplayName("POST /api/v1/incidents/triage sans jeton -> Refuse (401 Unauthorized)")
        void unauthenticated_shouldReturn401() throws Exception {
            mockMvc.perform(post("/api/v1/incidents/triage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"description\":\"Fuite d'eau\"}"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("POST /api/v1/incidents/triage en tant que PROPRIETAIRE -> Refuse (403 Forbidden)")
        void proprietaire_shouldReturn403() throws Exception {
            mockMvc.perform(post("/api/v1/incidents/triage")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"description\":\"Fuite d'eau\"}"))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("POST /api/v1/incidents/triage en tant que LOCATAIRE -> Retourne la suggestion IA (200 OK)")
        void locataire_shouldReturn200WithSuggestion() throws Exception {
            when(triageAiService.analyze(any())).thenReturn(new IncidentTriageSuggestion(
                "HAUTE", "GRAVE", "DEGAT_EAUX", true,
                "Fermez le robinet d'arret.", "Fuite d'eau active.", "fallback"
            ));

            mockMvc.perform(post("/api/v1/incidents/triage")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"description\":\"Fuite d'eau sous l'evier\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gravite").value("HAUTE"))
                .andExpect(jsonPath("$.graviteRm05").value("GRAVE"))
                .andExpect(jsonPath("$.categorie").value("DEGAT_EAUX"))
                .andExpect(jsonPath("$.rm05AlerteGrave").value(true));
        }

        @Test
        @DisplayName("POST /api/v1/incidents/triage avec description vide -> Rejete (400 Bad Request)")
        void blankDescription_shouldReturn400() throws Exception {
            mockMvc.perform(post("/api/v1/incidents/triage")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"description\":\"   \"}"))
                .andExpect(status().isBadRequest());
        }
    }
}
