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
import com.immogest.ms.maintenanceservice.controller.PrestataireController;
import com.immogest.ms.maintenanceservice.dto.ContratEntretienDto;
import com.immogest.ms.maintenanceservice.dto.ContratEntretienRequest;
import com.immogest.ms.maintenanceservice.dto.PrestataireDto;
import com.immogest.ms.maintenanceservice.dto.PrestataireRequest;
import com.immogest.ms.maintenanceservice.entity.ContratEntretien;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.exception.ResourceNotFoundException;
import com.immogest.ms.maintenanceservice.repository.ContratEntretienRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import com.immogest.ms.maintenanceservice.service.ContratEntretienService;
import com.immogest.ms.maintenanceservice.service.PrestataireService;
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
@DisplayName("F-15 : Prestataires et Contrats d'entretien")
class F15Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique métier Prestataires & Contrats")
    class BusinessLogic {

        @Mock
        private PrestataireRepository prestataireRepository;

        @Mock
        private ContratEntretienRepository contratRepository;

        @InjectMocks
        private PrestataireService prestataireService;

        @InjectMocks
        private ContratEntretienService contratService;

        @Test
        @DisplayName("Prestataire cree -> Enregistre avec actif=true par defaut")
        void createPrestataire_shouldSaveActive() {
            when(prestataireRepository.save(any(Prestataire.class))).thenAnswer(inv -> {
                Prestataire p = inv.getArgument(0);
                p.setId(1L);
                return p;
            });

            PrestataireDto dto = prestataireService.create(
                new PrestataireRequest("Plomberie Atlas", "PLOMBERIE", "atlas@plomb.ma", "0611223344")
            );

            assertEquals(1L, dto.id());
            assertTrue(dto.actif());
        }

        @Test
        @DisplayName("Desactivation prestataire -> Passe actif=false sans appeler delete() (historique preserve)")
        void desactiverPrestataire_shouldArchiveWithoutDeleting() {
            Prestataire existing = buildPrestataire(5L, true);
            when(prestataireRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(prestataireRepository.save(any(Prestataire.class))).thenAnswer(inv -> inv.getArgument(0));

            PrestataireDto dto = prestataireService.desactiver(5L);

            assertFalse(dto.actif());
            verify(prestataireRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Prestataire inexistant (#99) -> Erreur 404 (ResourceNotFoundException)")
        void getPrestataire_shouldThrowWhenMissing() {
            when(prestataireRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class, () -> prestataireService.getById(99L));
        }

        @Test
        @DisplayName("Contrat valide (prestataire actif, dates et montant > 0) -> Cree avec statut ACTIF")
        void createContrat_shouldSucceedWhenPrestataireActifAndDatesValid() {
            Prestataire p = buildPrestataire(1L, true);
            when(contratRepository.existsByReference("CTR-2026-01")).thenReturn(false);
            when(prestataireRepository.findById(1L)).thenReturn(Optional.of(p));
            when(contratRepository.save(any(ContratEntretien.class))).thenAnswer(inv -> {
                ContratEntretien c = inv.getArgument(0);
                c.setId(10L);
                return c;
            });

            ContratEntretienDto dto = contratService.create(new ContratEntretienRequest(
                1L, 42L, "CTR-2026-01",
                LocalDate.now(), LocalDate.now().plusYears(1),
                new BigDecimal("3600.00")
            ));

            assertEquals("ACTIF", dto.statut());
            assertEquals(42L, dto.bienId());
        }

        @Test
        @DisplayName("Contrat avec prestataire inactif -> Bloque par regle metier (BusinessException)")
        void createContrat_shouldRejectInactivePrestataire() {
            Prestataire inactive = buildPrestataire(1L, false);
            when(contratRepository.existsByReference("CTR-2026-02")).thenReturn(false);
            when(prestataireRepository.findById(1L)).thenReturn(Optional.of(inactive));

            assertThrows(BusinessException.class, () -> contratService.create(new ContratEntretienRequest(
                1L, 42L, "CTR-2026-02",
                LocalDate.now(), LocalDate.now().plusMonths(6),
                new BigDecimal("1200.00")
            )));
        }

        @Test
        @DisplayName("Contrat avec dateFin < dateDebut ou montant <= 0 -> Bloque par regle metier (BusinessException)")
        void createContrat_shouldRejectInvalidDatesOrNonPositiveAmount() {
            assertThrows(BusinessException.class, () -> contratService.create(new ContratEntretienRequest(
                1L, 42L, "CTR-BAD-DATE",
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 5, 1),
                new BigDecimal("1200.00")
            )));

            assertThrows(BusinessException.class, () -> contratService.create(new ContratEntretienRequest(
                1L, 42L, "CTR-ZERO",
                LocalDate.now(), LocalDate.now().plusMonths(3),
                BigDecimal.ZERO
            )));
        }

        @Test
        @DisplayName("Resiliation d'un contrat ACTIF -> Passe en statut RESILIE sans suppression")
        void resilierContrat_shouldSetStatutResilie() {
            ContratEntretien c = new ContratEntretien();
            c.setId(7L);
            c.setPrestataire(buildPrestataire(1L, true));
            c.setBienId(42L);
            c.setReference("CTR-7");
            c.setDateDebut(LocalDate.now());
            c.setDateFin(LocalDate.now().plusYears(1));
            c.setMontantAnnuel(new BigDecimal("2400.00"));
            c.setStatut("ACTIF");

            when(contratRepository.findById(7L)).thenReturn(Optional.of(c));
            when(contratRepository.save(any(ContratEntretien.class))).thenAnswer(inv -> inv.getArgument(0));

            assertEquals("RESILIE", contratService.resilier(7L).statut());
        }

        private Prestataire buildPrestataire(Long id, boolean actif) {
            Prestataire p = new Prestataire();
            p.setId(id);
            p.setNom("Atlas Services");
            p.setSpecialite("PLOMBERIE");
            p.setEmail("atlas@services.ma");
            p.setActif(actif);
            return p;
        }
    }

    @Nested
    @WebMvcTest(PrestataireController.class)
    @ContextConfiguration(classes = MaintenanceServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Sécurité RBAC F-15")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private PrestataireService prestataireService;

        private static final String VALID_BODY = """
            {"nom":"Plomberie Sud","specialite":"PLOMBERIE","email":"sud@plomb.ma","telephone":"0600000000"}
            """;

        @Test
        @DisplayName("GET /prestataires sans jeton JWT -> Serveur bloque l'acces (401 Unauthorized)")
        void unauthenticated_shouldReturn401() throws Exception {
            mockMvc.perform(get("/api/v1/maintenance/prestataires"))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("GET /prestataires en tant que LOCATAIRE -> Acces refuse comme prevu (403 Forbidden)")
        void locataire_shouldReturn403() throws Exception {
            mockMvc.perform(get("/api/v1/maintenance/prestataires")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PROPRIETAIRE : GET /prestataires autorise (200 OK) | POST /prestataires refuse (403 Forbidden)")
        void proprietaire_readOnlyAllowedAndWriteForbidden() throws Exception {
            when(prestataireService.list(true, null)).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/maintenance/prestataires")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/maintenance/prestataires")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_BODY)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GESTIONNAIRE : POST /prestataires -> Creation autorisee (201 Created)")
        void gestionnaire_canCreatePrestataire() throws Exception {
            when(prestataireService.create(any())).thenReturn(
                new PrestataireDto(1L, "Plomberie Sud", "PLOMBERIE", "sud@plomb.ma", "0600000000", true, LocalDateTime.now())
            );

            mockMvc.perform(post("/api/v1/maintenance/prestataires")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(VALID_BODY)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isCreated());
        }
    }
}
