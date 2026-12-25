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
import com.immogest.ms.rentservice.dto.PaiementDto;
import com.immogest.ms.rentservice.dto.PaiementRequest;
import com.immogest.ms.rentservice.dto.SoldeAppelDto;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.entity.DossierImpaye;
import com.immogest.ms.rentservice.entity.Paiement;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.exception.BusinessException;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import com.immogest.ms.rentservice.repository.DossierImpayeRepository;
import com.immogest.ms.rentservice.repository.PaiementRepository;
import com.immogest.ms.rentservice.service.AppelLoyerService;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.service.PaiementService;
import com.immogest.ms.rentservice.service.ReversementService;
import com.immogest.ms.rentservice.soap.GarantieSoapClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
@DisplayName("F-23 : Enregistrement des paiements, calcul du solde & impayes")
class F23Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Paiements, Solde & Impayes")
    class BusinessLogic {

        @Mock
        private AppelLoyerRepository appelLoyerRepository;

        @Mock
        private PaiementRepository paiementRepository;

        @Mock
        private DossierImpayeRepository dossierImpayeRepository;

        @Mock
        private RentEventPublisher eventPublisher;

        @Mock
        private GarantieSoapClient garantieSoapClient;

        @InjectMocks
        private PaiementService paiementService;

        @InjectMocks
        private ImpayeService impayeService;

        @Test
        @DisplayName("Paiement partiel puis solde final -> Passe PARTIEL puis PAYE avec quittance et PaiementRecu")
        void paiementPartielPuisTotal() {
            AppelLoyer appel = new AppelLoyer();
            appel.setId(100L);
            appel.setBailId(10L);
            appel.setMois(5);
            appel.setAnnee(2026);
            appel.setMontantTotal(new BigDecimal("5000.00"));
            appel.setStatut("EMIS");

            when(appelLoyerRepository.findById(100L)).thenReturn(Optional.of(appel));
            when(paiementRepository.sumMontantByAppelLoyerId(100L))
                .thenReturn(BigDecimal.ZERO)
                .thenReturn(new BigDecimal("2000.00"));
            when(paiementRepository.save(any(Paiement.class))).thenAnswer(inv -> {
                Paiement p = inv.getArgument(0);
                p.setId(1L);
                p.setDatePaiement(LocalDateTime.now());
                return p;
            });

            PaiementDto partiel = paiementService.enregistrerPaiement(
                new PaiementRequest(100L, new BigDecimal("2000.00"), "VIREMENT", "VIR-01")
            );
            assertEquals("PARTIEL", appel.getStatut());
            assertNull(partiel.refQuittancePdf());

            PaiementDto solde = paiementService.enregistrerPaiement(
                new PaiementRequest(100L, new BigDecimal("3000.00"), "CARTE", "CB-02")
            );
            assertEquals("PAYE", appel.getStatut());
            assertNotNull(solde.refQuittancePdf());
            verify(eventPublisher, times(2)).publishPaiementRecu(any(), eq(100L), eq(10L), any(), any(), any());
        }

        @Test
        @DisplayName("Paiement depassant le reste a payer -> Bloque (BusinessException)")
        void paiementDepassantReste_bloque() {
            AppelLoyer appel = new AppelLoyer();
            appel.setId(101L);
            appel.setMontantTotal(new BigDecimal("3000.00"));
            appel.setStatut("PARTIEL");

            when(appelLoyerRepository.findById(101L)).thenReturn(Optional.of(appel));
            when(paiementRepository.sumMontantByAppelLoyerId(101L)).thenReturn(new BigDecimal("2000.00"));

            assertThrows(BusinessException.class, () -> paiementService.enregistrerPaiement(
                new PaiementRequest(101L, new BigDecimal("1500.00"), "ESPECES", null)
            ));
        }

        @Test
        @DisplayName("Calcul du solde d'un appel -> Retourne totalPaye et resteAPayer exacts")
        void calculSoldeAppel() {
            AppelLoyer appel = new AppelLoyer();
            appel.setId(102L);
            appel.setBailId(12L);
            appel.setMontantTotal(new BigDecimal("4500.00"));
            appel.setStatut("PARTIEL");

            when(appelLoyerRepository.findById(102L)).thenReturn(Optional.of(appel));
            when(paiementRepository.sumMontantByAppelLoyerId(102L)).thenReturn(new BigDecimal("1500.00"));
            when(paiementRepository.findByAppelLoyerIdOrderByDatePaiementDesc(102L)).thenReturn(List.of());

            SoldeAppelDto solde = paiementService.getSoldeAppel(102L);
            assertEquals(new BigDecimal("1500.00"), solde.totalPaye());
            assertEquals(new BigDecimal("3000.00"), solde.resteAPayer());
        }

        @Test
        @DisplayName("RM-06 : Plus de 2 mois impayes sur le meme bail -> Active procedureRecouvrement=true (RECOUVREMENT)")
        void rm06_recouvrementSiPlusDeDeuxImpayes() {
            AppelLoyer appel = new AppelLoyer();
            appel.setId(200L);
            appel.setBailId(77L);
            appel.setMontantTotal(new BigDecimal("4000.00"));
            appel.setDateEcheance(LocalDate.of(2026, 3, 5));
            appel.setStatut("EMIS");

            when(appelLoyerRepository.findByStatutInAndDateEcheanceBefore(any(), any()))
                .thenReturn(List.of(appel));
            when(dossierImpayeRepository.findByAppelLoyerId(200L)).thenReturn(Optional.empty());
            when(dossierImpayeRepository.countByBailId(77L)).thenReturn(2L);
            when(dossierImpayeRepository.save(any(DossierImpaye.class))).thenAnswer(inv -> {
                DossierImpaye d = inv.getArgument(0);
                d.setId(88L);
                return d;
            });

            var result = impayeService.detecterImpayes(LocalDate.of(2026, 4, 1));

            assertEquals(1, result.size());
            assertTrue(result.get(0).procedureRecouvrement());
            assertEquals("RECOUVREMENT", result.get(0).statutGarantie());
            verify(garantieSoapClient, never()).declareImpaye(any(), any(), any());
            verify(eventPublisher).publishLoyerImpayeDetecte(88L, 200L, 77L, "RECOUVREMENT", true);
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
        @DisplayName("POST /paiements sans jeton JWT -> Refuse (401 Unauthorized)")
        void paiement_unauthenticated_401() throws Exception {
            mockMvc.perform(post("/api/v1/rents/paiements"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("POST /impayes/detecter en tant que LOCATAIRE -> Refuse (403 Forbidden)")
        void detecterImpayes_locataire_403() throws Exception {
            mockMvc.perform(post("/api/v1/rents/impayes/detecter")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("POST /paiements en tant que LOCATAIRE -> Autorise (201 Created)")
        void paiement_locataire_201() throws Exception {
            when(paiementService.enregistrerPaiement(any()))
                .thenReturn(new PaiementDto(1L, 100L, new BigDecimal("4500.00"), "CARTE", "TX1", "q.pdf", LocalDateTime.now()));

            mockMvc.perform(post("/api/v1/rents/paiements")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "appelLoyerId": 100,
                          "montant": 4500.00,
                          "modePaiement": "CARTE"
                        }
                        """))
                .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("GET /appels/{id}/solde en tant que PROPRIETAIRE -> Autorise (200 OK)")
        void solde_proprietaire_200() throws Exception {
            when(paiementService.getSoldeAppel(100L))
                .thenReturn(new SoldeAppelDto(100L, 10L, new BigDecimal("4500.00"), BigDecimal.ZERO, new BigDecimal("4500.00"), "EMIS", List.of()));

            mockMvc.perform(get("/api/v1/rents/appels/100/solde")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());
        }
    }
}
