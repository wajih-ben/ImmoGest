package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.rentservice.RentServiceApplication;
import com.immogest.ms.rentservice.config.SecurityConfig;
import com.immogest.ms.rentservice.controller.RentController;
import com.immogest.ms.rentservice.dto.ReversementDto;
import com.immogest.ms.rentservice.dto.ReversementRequest;
import com.immogest.ms.rentservice.entity.ReversementProprietaire;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.repository.ReversementProprietaireRepository;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.service.PaiementService;
import com.immogest.ms.rentservice.service.ReversementService;
import com.immogest.ms.rentservice.service.ReversementService.PreparedReversementResult;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-24 : Reversement mensuel aux proprietaires & honoraires agence")
class F24Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Reversements & Honoraires")
    class BusinessLogic {

        @Mock
        private ReversementProprietaireRepository reversementRepository;

        @Mock
        private RentEventPublisher eventPublisher;

        @InjectMocks
        private ReversementService reversementService;

        @Test
        @DisplayName("Preparation reversement avec taux 8% -> Calcule honoraires=400.00 et montantNet=4600.00 en statut PREPARE")
        void preparerReversement_calculeHonorairesEtNet() {
            when(reversementRepository.findByProprietaireIdAndBienIdAndMoisAndAnnee(40L, 20L, 5, 2026))
                .thenReturn(Optional.empty());
            when(reversementRepository.save(any(ReversementProprietaire.class))).thenAnswer(inv -> {
                ReversementProprietaire r = inv.getArgument(0);
                r.setId(1L);
                return r;
            });

            PreparedReversementResult res = reversementService.preparerReversement(
                new ReversementRequest(40L, 20L, 5, 2026, new BigDecimal("5000.00"), new BigDecimal("8.00"))
            );

            assertTrue(res.created());
            assertEquals("PREPARE", res.dto().statut());
            assertEquals(new BigDecimal("400.00"), res.dto().honorairesAgence());
            assertEquals(new BigDecimal("4600.00"), res.dto().montantNet());
        }

        @Test
        @DisplayName("Idempotence reversement deja prepare -> Retourne l'existant sans doublon")
        void preparerReversement_idempotent() {
            ReversementProprietaire existing = new ReversementProprietaire();
            existing.setId(15L);
            existing.setProprietaireId(40L);
            existing.setBienId(20L);
            existing.setMois(5);
            existing.setAnnee(2026);
            existing.setMontantBrut(new BigDecimal("5000.00"));
            existing.setHonorairesAgence(new BigDecimal("400.00"));
            existing.setMontantNet(new BigDecimal("4600.00"));
            existing.setStatut("PREPARE");

            when(reversementRepository.findByProprietaireIdAndBienIdAndMoisAndAnnee(40L, 20L, 5, 2026))
                .thenReturn(Optional.of(existing));

            PreparedReversementResult res = reversementService.preparerReversement(
                new ReversementRequest(40L, 20L, 5, 2026, new BigDecimal("5000.00"), null)
            );

            assertFalse(res.created());
            assertEquals(15L, res.dto().id());
            verify(reversementRepository, never()).save(any());
        }

        @Test
        @DisplayName("Validation versement -> Passe en VERSE, dateReversement renseignee et publie ReversementEffectue")
        void verserReversement_passeVerseEtPublie() {
            ReversementProprietaire rev = new ReversementProprietaire();
            rev.setId(22L);
            rev.setProprietaireId(40L);
            rev.setBienId(20L);
            rev.setMois(5);
            rev.setAnnee(2026);
            rev.setMontantBrut(new BigDecimal("5000.00"));
            rev.setHonorairesAgence(new BigDecimal("400.00"));
            rev.setMontantNet(new BigDecimal("4600.00"));
            rev.setStatut("PREPARE");

            when(reversementRepository.findById(22L)).thenReturn(Optional.of(rev));
            when(reversementRepository.save(any(ReversementProprietaire.class))).thenAnswer(inv -> inv.getArgument(0));

            ReversementDto dto = reversementService.verserReversement(22L);

            assertEquals("VERSE", dto.statut());
            assertNotNull(dto.dateReversement());
            verify(eventPublisher).publishReversementEffectue(22L, 40L, 20L, 5, 2026, new BigDecimal("4600.00"));
        }

        @Test
        @DisplayName("Double versement ou montantBrut <= 0 -> Bloque (BusinessException)")
        void verserOuPreparerInvalide_bloque() {
            ReversementProprietaire dejaVerse = new ReversementProprietaire();
            dejaVerse.setId(23L);
            dejaVerse.setStatut("VERSE");
            when(reversementRepository.findById(23L)).thenReturn(Optional.of(dejaVerse));

            assertThrows(BusinessException.class, () -> reversementService.verserReversement(23L));
            assertThrows(BusinessException.class, () -> reversementService.preparerReversement(
                new ReversementRequest(40L, 20L, 5, 2026, BigDecimal.ZERO, new BigDecimal("8"))
            ));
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
        @DisplayName("GET /reversements sans jeton JWT -> Refuse (401 Unauthorized)")
        void listReversements_unauthenticated_401() throws Exception {
            mockMvc.perform(get("/api/v1/rents/reversements?proprietaireId=40"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("PATCH /reversements/{id}/verser en tant que LOCATAIRE ou PROPRIETAIRE -> Refuse (403 Forbidden)")
        void verser_nonComptable_403() throws Exception {
            mockMvc.perform(patch("/api/v1/rents/reversements/1/verser")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("POST /reversements et PATCH /verser en tant que COMPTABLE -> Autorises (201 et 200)")
        void preparerEtVerser_comptable_autorises() throws Exception {
            ReversementDto dto = new ReversementDto(
                1L, 40L, 20L, 5, 2026,
                new BigDecimal("5000.00"), new BigDecimal("400.00"), new BigDecimal("4600.00"),
                "PREPARE", null
            );
            when(reversementService.preparerReversement(any()))
                .thenReturn(new PreparedReversementResult(dto, true));
            when(reversementService.verserReversement(1L))
                .thenReturn(new ReversementDto(
                    1L, 40L, 20L, 5, 2026,
                    new BigDecimal("5000.00"), new BigDecimal("400.00"), new BigDecimal("4600.00"),
                    "VERSE", LocalDate.now()
                ));

            mockMvc.perform(post("/api/v1/rents/reversements")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_COMPTABLE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "proprietaireId": 40,
                          "bienId": 20,
                          "mois": 5,
                          "annee": 2026,
                          "montantBrut": 5000.00,
                          "tauxHonoraires": 8.00
                        }
                        """))
                .andExpect(status().isCreated());

            mockMvc.perform(patch("/api/v1/rents/reversements/1/verser")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_COMPTABLE"))))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /reversements en tant que PROPRIETAIRE -> Autorise (200 OK)")
        void listReversements_proprietaire_200() throws Exception {
            when(reversementService.listByProprietaire(40L)).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/rents/reversements?proprietaireId=40")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
