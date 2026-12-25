package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.maintenanceservice.MaintenanceServiceApplication;
import com.immogest.ms.maintenanceservice.config.SecurityConfig;
import com.immogest.ms.maintenanceservice.controller.OrdreInterventionController;
import com.immogest.ms.maintenanceservice.dto.HistoriqueCoutsBienDto;
import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.repository.DevisRepository;
import com.immogest.ms.maintenanceservice.repository.OrdreInterventionRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import com.immogest.ms.maintenanceservice.service.OrdreInterventionService;
import java.math.BigDecimal;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-18 : Historique des interventions et de leurs couts")
class F18Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Historique & Couts")
    class BusinessLogic {

        @Mock
        private OrdreInterventionRepository ordreRepository;

        @Mock
        private DevisRepository devisRepository;

        @Mock
        private PrestataireRepository prestataireRepository;

        @InjectMocks
        private OrdreInterventionService service;

        @Test
        @DisplayName("Calcul historique et cout total d'un bien -> Additionne uniquement les ordres TERMINE")
        void getHistoriqueEtCouts_shouldSumCompletedCosts() {
            OrdreIntervention o1 = buildOrdre(1L, "TERMINE", "1200.00");
            OrdreIntervention o2 = buildOrdre(2L, "TERMINE", "850.50");
            OrdreIntervention o3 = buildOrdre(3L, "EN_COURS", null);

            when(ordreRepository.findByBienIdOrderByDateCreationDesc(10L)).thenReturn(List.of(o1, o2, o3));

            HistoriqueCoutsBienDto result = service.getHistoriqueEtCouts(10L, null, null);

            assertEquals(10L, result.bienId());
            assertEquals(3, result.totalInterventions());
            assertEquals(2, result.interventionsTerminees());
            assertEquals(new BigDecimal("2050.50"), result.coutTotalInterventions());
        }

        @Test
        @DisplayName("Filtrage historique par periode valide -> Appelle requete entre dateDebut et dateFin")
        void getHistoriqueEtCouts_withDateRange_shouldFilter() {
            OrdreIntervention o1 = buildOrdre(1L, "TERMINE", "500.00");
            when(ordreRepository.findByBienIdAndDateCreationBetweenOrderByDateCreationDesc(
                eq(10L), any(LocalDateTime.class), any(LocalDateTime.class)
            )).thenReturn(List.of(o1));

            HistoriqueCoutsBienDto result = service.getHistoriqueEtCouts(
                10L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)
            );

            assertEquals(1, result.totalInterventions());
            assertEquals(new BigDecimal("500.00"), result.coutTotalInterventions());
        }

        @Test
        @DisplayName("Periode invalide (dateFin < dateDebut) -> Bloque (BusinessException)")
        void getHistoriqueEtCouts_invalidDates_shouldThrow() {
            assertThrows(BusinessException.class, () -> service.getHistoriqueEtCouts(
                10L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 9, 1)
            ));
        }

        private OrdreIntervention buildOrdre(Long id, String statut, String cout) {
            OrdreIntervention o = new OrdreIntervention();
            o.setId(id);
            o.setBienId(10L);
            o.setTitre("Travaux #" + id);
            o.setStatut(statut);
            if (cout != null) {
                o.setCoutFinal(new BigDecimal(cout));
            }
            return o;
        }
    }

    @Nested
    @WebMvcTest(OrdreInterventionController.class)
    @ContextConfiguration(classes = MaintenanceServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-18")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private OrdreInterventionService service;

        @Test
        @DisplayName("GET /historique-couts en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void locataire_shouldBeForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/maintenance/interventions/biens/10/historique-couts")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PROPRIETAIRE et COMPTABLE : GET /historique-couts -> Autorise (200 OK)")
        void proprietaireAndComptable_canViewHistoryAndCosts() throws Exception {
            when(service.getHistoriqueEtCouts(10L, null, null)).thenReturn(
                new HistoriqueCoutsBienDto(10L, 2, 2, new BigDecimal("2050.50"), List.of())
            );

            mockMvc.perform(get("/api/v1/maintenance/interventions/biens/10/historique-couts")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coutTotalInterventions").value(2050.50));

            mockMvc.perform(get("/api/v1/maintenance/interventions/biens/10/historique-couts")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_COMPTABLE"))))
                .andExpect(status().isOk());
        }
    }
}
