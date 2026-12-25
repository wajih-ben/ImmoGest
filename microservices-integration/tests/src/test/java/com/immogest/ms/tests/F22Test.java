package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.rentservice.RentServiceApplication;
import com.immogest.ms.rentservice.config.SecurityConfig;
import com.immogest.ms.rentservice.controller.RentController;
import com.immogest.ms.rentservice.dto.AppelLoyerDto;
import com.immogest.ms.rentservice.dto.AppelLoyerRequest;
import com.immogest.ms.rentservice.dto.CreateScheduleRequest;
import com.immogest.ms.rentservice.dto.ScheduleCreatedDto;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.AppelLoyerService.EmittedAppelResult;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.service.PaiementService;
import com.immogest.ms.rentservice.service.ReversementService;
import java.math.BigDecimal;
import java.time.LocalDate;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-22 : Appel de loyer mensuel automatique & creation d'echeancier")
class F22Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Echeancier & Appels")
    class BusinessLogic {

        @Mock
        private AppelLoyerRepository appelLoyerRepository;

        @Mock
        private RentEventPublisher eventPublisher;

        @InjectMocks
        private AppelLoyerService appelLoyerService;

        @Test
        @DisplayName("Creation echeancier sur 3 mois -> Genere 3 appels EMIS et publie 3 AppelLoyerEmis")
        void createSchedule_validThreeMonths() {
            when(appelLoyerRepository.findByBailIdAndMoisAndAnnee(any(), any(), any()))
                .thenReturn(Optional.empty());
            when(appelLoyerRepository.save(any(AppelLoyer.class))).thenAnswer(inv -> {
                AppelLoyer a = inv.getArgument(0);
                a.setId(a.getMois().longValue());
                return a;
            });

            CreateScheduleRequest req = new CreateScheduleRequest(
                10L, 20L, 30L, 40L,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 3, 31),
                new BigDecimal("4500.00"),
                new BigDecimal("300.00"),
                "bail-10-init"
            );

            ScheduleCreatedDto res = appelLoyerService.createSchedule(req);

            assertEquals(3, res.totalAppels());
            assertEquals(3, res.nouveauxAppels());
            assertEquals(0, res.dejaExistants());
            assertFalse(res.alreadyExisted());
            assertEquals(new BigDecimal("4800.00"), res.appels().get(0).montantTotal());
            verify(eventPublisher, times(3)).publishAppelLoyerEmis(any(), eq(10L), eq(30L), any(), eq(2026), eq(new BigDecimal("4800.00")));
        }

        @Test
        @DisplayName("Idempotence echeancier deja existant -> Ne recree aucun doublon (alreadyExisted=true)")
        void createSchedule_idempotentWhenAlreadyExists() {
            AppelLoyer existing = new AppelLoyer();
            existing.setId(99L);
            existing.setBailId(10L);
            existing.setLocataireId(30L);
            existing.setMois(1);
            existing.setAnnee(2026);
            existing.setMontantLoyer(new BigDecimal("4500.00"));
            existing.setMontantCharges(new BigDecimal("300.00"));
            existing.setMontantTotal(new BigDecimal("4800.00"));
            existing.setDateEcheance(LocalDate.of(2026, 1, 5));
            existing.setStatut("EMIS");

            when(appelLoyerRepository.findByBailIdAndMoisAndAnnee(10L, 1, 2026))
                .thenReturn(Optional.of(existing));

            CreateScheduleRequest req = new CreateScheduleRequest(
                10L, 20L, 30L, 40L,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
                new BigDecimal("4500.00"),
                new BigDecimal("300.00"),
                "bail-10-init"
            );

            ScheduleCreatedDto res = appelLoyerService.createSchedule(req);

            assertTrue(res.alreadyExisted());
            assertEquals(0, res.nouveauxAppels());
            assertEquals(1, res.dejaExistants());
            verify(appelLoyerRepository, never()).save(any());
            verify(eventPublisher, never()).publishAppelLoyerEmis(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Echeancier avec dateFin < dateDebut ou loyer <= 0 -> Bloque (BusinessException)")
        void createSchedule_invalidDatesOrAmount() {
            CreateScheduleRequest badDates = new CreateScheduleRequest(
                10L, 20L, 30L, 40L,
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 4, 1),
                new BigDecimal("4000.00"),
                BigDecimal.ZERO,
                null
            );
            assertThrows(BusinessException.class, () -> appelLoyerService.createSchedule(badDates));

            CreateScheduleRequest badAmount = new CreateScheduleRequest(
                10L, 20L, 30L, 40L,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 2, 1),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null
            );
            assertThrows(BusinessException.class, () -> appelLoyerService.createSchedule(badAmount));
        }

        @Test
        @DisplayName("Emission appel mensuel unique -> Cree en statut EMIS et publie AppelLoyerEmis")
        void emettreAppel_createsAndPublishesEvent() {
            when(appelLoyerRepository.findByBailIdAndMoisAndAnnee(12L, 6, 2026)).thenReturn(Optional.empty());
            when(appelLoyerRepository.save(any(AppelLoyer.class))).thenAnswer(inv -> {
                AppelLoyer a = inv.getArgument(0);
                a.setId(501L);
                return a;
            });

            AppelLoyerRequest req = new AppelLoyerRequest(
                12L, 35L, 6, 2026,
                new BigDecimal("5000.00"),
                new BigDecimal("250.00"),
                null
            );

            EmittedAppelResult res = appelLoyerService.emettreAppel(req);

            assertTrue(res.created());
            assertEquals("EMIS", res.dto().statut());
            assertEquals(new BigDecimal("5250.00"), res.dto().montantTotal());
            assertEquals(LocalDate.of(2026, 6, 5), res.dto().dateEcheance());
            verify(eventPublisher).publishAppelLoyerEmis(501L, 12L, 35L, 6, 2026, new BigDecimal("5250.00"));
        }
    }

    @Nested
    @WebMvcTest(RentController.class)
    @ContextConfiguration(classes = RentServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC (Clerk JWT)")
    class RbacSecurity {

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
        @DisplayName("GET /loyers sans jeton JWT -> Refuse (401 Unauthorized)")
        void listLoyers_unauthenticated_401() throws Exception {
            mockMvc.perform(get("/api/v1/rents/loyers?bailId=10"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("POST /schedules en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void createSchedule_locataire_403() throws Exception {
            mockMvc.perform(post("/api/v1/rents/schedules")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "bailId": 10,
                          "locataireId": 30,
                          "dateDebut": "2026-01-01",
                          "dateFin": "2026-03-31",
                          "loyerMensuel": 4500.00
                        }
                        """))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("POST /schedules en tant que GESTIONNAIRE -> Cree (201 Created) ou Idempotent (200 OK)")
        void createSchedule_gestionnaire_201And200() throws Exception {
            when(appelLoyerService.createSchedule(any()))
                .thenReturn(new ScheduleCreatedDto(10L, 3, 3, 0, false, List.of()))
                .thenReturn(new ScheduleCreatedDto(10L, 3, 0, 3, true, List.of()));

            String body = """
                {
                  "bailId": 10,
                  "locataireId": 30,
                  "dateDebut": "2026-01-01",
                  "dateFin": "2026-03-31",
                  "loyerMensuel": 4500.00
                }
                """;

            mockMvc.perform(post("/api/v1/rents/schedules")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isCreated());

            mockMvc.perform(post("/api/v1/rents/schedules")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /loyers en tant que LOCATAIRE -> Autorise (200 OK)")
        void listLoyers_locataire_200() throws Exception {
            when(appelLoyerService.listLoyers(eq(10L), any(Pageable.class)))
                .thenReturn(new PageImpl<AppelLoyerDto>(List.of()));

            mockMvc.perform(get("/api/v1/rents/loyers?bailId=10")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
