package com.immogest.ms.tests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.incidentservice.IncidentServiceApplication;
import com.immogest.ms.incidentservice.controller.IncidentController;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.service.IncidentService;
import com.immogest.ms.maintenanceservice.MaintenanceServiceApplication;
import com.immogest.ms.maintenanceservice.controller.OrdreInterventionController;
import com.immogest.ms.maintenanceservice.dto.HistoriqueCoutsBienDto;
import com.immogest.ms.maintenanceservice.service.OrdreInterventionService;
import com.immogest.ms.rentservice.RentServiceApplication;
import com.immogest.ms.rentservice.controller.RentController;
import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.service.PaiementService;
import com.immogest.ms.rentservice.service.ReversementService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("S-07 : Controle de propriete ressource dans E3 (LOCATAIRE / PROPRIETAIRE)")
class S07Test {

    @Nested
    @WebMvcTest(RentController.class)
    @ContextConfiguration(classes = RentServiceApplication.class)
    @Import(com.immogest.ms.rentservice.config.SecurityConfig.class)
    @DisplayName("S-07 rent-service")
    class RentOwnership {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private AppelLoyerService appelLoyerService;

        @MockBean
        private PaiementService paiementService;

        @MockBean
        private ImpayeService impayeService;

        @MockBean
        private ReversementService reversementService;

        @Test
        @DisplayName("S-07 PROPRIETAIRE : GET /reversements d'un autre proprietaire -> Refuse (403 Forbidden)")
        void proprietaire_foreignReversement_403() throws Exception {
            mockMvc.perform(get("/api/v1/rents/reversements?proprietaireId=99")
                    .with(jwt().jwt(j -> j.claim("proprietaireId", 40L))
                        .authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("S-07 LOCATAIRE : GET /loyers d'un autre locataire -> Refuse (403 Forbidden)")
        void locataire_foreignLoyers_403() throws Exception {
            AppelLoyerDto other = new AppelLoyerDto(
                1L, 10L, 99L, 4, 2026,
                new BigDecimal("4500.00"), new BigDecimal("300.00"), new BigDecimal("4800.00"),
                LocalDate.of(2026, 4, 5), "EMIS", LocalDateTime.now()
            );
            when(appelLoyerService.listLoyers(eq(10L), any())).thenReturn(new PageImpl<>(List.of(other)));

            mockMvc.perform(get("/api/v1/rents/loyers?bailId=10")
                    .with(jwt().jwt(j -> j.claim("locataireId", 88L))
                        .authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }
    }

    @Nested
    @WebMvcTest(IncidentController.class)
    @ContextConfiguration(classes = IncidentServiceApplication.class)
    @Import(com.immogest.ms.incidentservice.config.SecurityConfig.class)
    @DisplayName("S-07 incident-service")
    class IncidentOwnership {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private IncidentService incidentService;

        @Test
        @DisplayName("S-07 LOCATAIRE : POST /incidents pour un autre locataire -> Refuse (403 Forbidden)")
        void locataire_foreignDeclare_403() throws Exception {
            mockMvc.perform(post("/api/v1/incidents")
                    .with(jwt().jwt(j -> j.claim("locataireId", 88L))
                        .authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"bienId":10,"bailId":42,"locataireId":99,"categorie":"PLOMBERIE","description":"Fuite"}
                        """))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("S-07 LOCATAIRE : GET /incidents/{id} d'un autre locataire -> Refuse (403 Forbidden)")
        void locataire_foreignRead_403() throws Exception {
            IncidentDto other = new IncidentDto(
                5L, "INC-5", 10L, 42L, 99L, null, "PLOMBERIE", "NORMALE", "DECLARE",
                "Fuite", false, LocalDateTime.now(), null
            );
            when(incidentService.getById(5L)).thenReturn(other);

            mockMvc.perform(get("/api/v1/incidents/5")
                    .with(jwt().jwt(j -> j.claim("locataireId", 88L))
                        .authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }
    }

    @Nested
    @WebMvcTest(OrdreInterventionController.class)
    @ContextConfiguration(classes = MaintenanceServiceApplication.class)
    @Import(com.immogest.ms.maintenanceservice.config.SecurityConfig.class)
    @DisplayName("S-07 maintenance-service")
    class MaintenanceOwnership {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private OrdreInterventionService service;

        @Test
        @DisplayName("S-07 PROPRIETAIRE : GET /historique-couts d'un bien hors portefeuille -> Refuse (403 Forbidden)")
        void proprietaire_foreignBien_403() throws Exception {
            mockMvc.perform(get("/api/v1/maintenance/interventions/biens/99/historique-couts")
                    .with(jwt().jwt(j -> j.claim("bienIds", List.of(20L)))
                        .authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("S-07 PROPRIETAIRE : GET /historique-couts de son propre bien -> Autorise (200 OK)")
        void proprietaire_ownBien_200() throws Exception {
            when(service.getHistoriqueEtCouts(20L, null, null))
                .thenReturn(new HistoriqueCoutsBienDto(20L, 0L, 0L, BigDecimal.ZERO, List.of()));

            mockMvc.perform(get("/api/v1/maintenance/interventions/biens/20/historique-couts")
                    .with(jwt().jwt(j -> j.claim("bienIds", List.of(20L)))
                        .authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
