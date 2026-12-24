package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.maintenanceservice.MaintenanceServiceApplication;
import com.immogest.ms.maintenanceservice.config.SecurityConfig;
import com.immogest.ms.maintenanceservice.controller.OrdreInterventionController;
import com.immogest.ms.maintenanceservice.dto.*;
import com.immogest.ms.maintenanceservice.entity.Devis;
import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.repository.DevisRepository;
import com.immogest.ms.maintenanceservice.repository.OrdreInterventionRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import com.immogest.ms.maintenanceservice.service.OrdreInterventionService;
import java.math.BigDecimal;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-16 : Ordres d'intervention, Devis et Validation proprietaire")
class F16Test {

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("Logique metier Ordres & Devis")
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
        @DisplayName("Creation d'un ordre d'intervention valide -> Enregistre en statut CREE")
        void createOrdre_shouldSaveWithStatutCree() {
            when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> {
                OrdreIntervention o = inv.getArgument(0);
                o.setId(1L);
                return o;
            });

            OrdreInterventionDto dto = service.createOrdre(
                new OrdreInterventionRequest(10L, 5L, null, "Fuite salle de bain", "Joint a changer")
            );

            assertEquals(1L, dto.id());
            assertEquals("CREE", dto.statut());
            assertEquals(10L, dto.bienId());
        }

        @Test
        @DisplayName("Soumission d'un devis sur ordre deja TERMINE -> Bloque (BusinessException)")
        void soumettreDevis_shouldRejectFinishedOrdre() {
            OrdreIntervention ordre = buildOrdre(1L, "TERMINE");
            when(ordreRepository.findById(1L)).thenReturn(Optional.of(ordre));

            assertThrows(BusinessException.class, () -> service.soumettreDevis(
                1L, new DevisRequest(2L, new BigDecimal("800.00"), false)
            ));
        }

        @Test
        @DisplayName("Soumission d'un devis <= 5000 MAD avec prestataire actif -> Ordre passe en ATTENTE_DEVIS")
        void soumettreDevis_shouldPassToAttenteDevis() {
            OrdreIntervention ordre = buildOrdre(1L, "CREE");
            Prestataire p = buildPrestataire(2L, true);
            when(ordreRepository.findById(1L)).thenReturn(Optional.of(ordre));
            when(prestataireRepository.findById(2L)).thenReturn(Optional.of(p));
            when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));
            when(devisRepository.save(any(Devis.class))).thenAnswer(inv -> {
                Devis d = inv.getArgument(0);
                d.setId(20L);
                return d;
            });

            DevisDto dto = service.soumettreDevis(1L, new DevisRequest(2L, new BigDecimal("1500.00"), false));

            assertEquals("SOUMIS", dto.statut());
            assertEquals("ATTENTE_DEVIS", ordre.getStatut());
        }

        @Test
        @DisplayName("Validation d'un devis par le PROPRIETAIRE -> Devis ACCEPTE, autre devis REFUSE, ordre EN_COURS")
        void validerDevis_shouldAcceptAndStartOrdre() {
            OrdreIntervention ordre = buildOrdre(1L, "ATTENTE_DEVIS");
            Prestataire p = buildPrestataire(2L, true);
            Devis d1 = buildDevis(20L, ordre, p, "SOUMIS");
            Devis d2 = buildDevis(21L, ordre, p, "SOUMIS");

            when(devisRepository.findById(20L)).thenReturn(Optional.of(d1));
            when(devisRepository.save(any(Devis.class))).thenAnswer(inv -> inv.getArgument(0));
            when(devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(1L)).thenReturn(List.of(d1, d2));
            when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));

            DevisDto result = service.validerDevis(20L, true);

            assertEquals("ACCEPTE", result.statut());
            assertTrue(result.valideProprietaire());
            assertEquals("REFUSE", d2.getStatut());
            assertEquals("EN_COURS", ordre.getStatut());
        }

        @Test
        @DisplayName("Refus d'un devis SOUMIS -> Devis passe en REFUSE et ordre reste en ATTENTE_DEVIS")
        void refuserDevis_shouldSetStatutRefuse() {
            OrdreIntervention ordre = buildOrdre(1L, "ATTENTE_ACCORD_PROPRIO");
            Devis d = buildDevis(20L, ordre, buildPrestataire(2L, true), "SOUMIS");

            when(devisRepository.findById(20L)).thenReturn(Optional.of(d));
            when(devisRepository.save(any(Devis.class))).thenAnswer(inv -> inv.getArgument(0));
            when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));

            DevisDto result = service.refuserDevis(20L);

            assertEquals("REFUSE", result.statut());
            assertEquals("ATTENTE_DEVIS", ordre.getStatut());
        }

        @Test
        @DisplayName("Cloture d'un ordre avec cout final -> Statut TERMINE et dateCloture renseignee")
        void cloturer_shouldSetTermineAndCost() {
            OrdreIntervention ordre = buildOrdre(1L, "EN_COURS");
            when(ordreRepository.findById(1L)).thenReturn(Optional.of(ordre));
            when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));

            OrdreInterventionDto result = service.cloturer(1L, new ClotureInterventionRequest(new BigDecimal("1450.00")));

            assertEquals("TERMINE", result.statut());
            assertEquals(new BigDecimal("1450.00"), result.coutFinal());
            assertNotNull(result.dateCloture());
        }

        private OrdreIntervention buildOrdre(Long id, String statut) {
            OrdreIntervention o = new OrdreIntervention();
            o.setId(id);
            o.setBienId(10L);
            o.setTitre("Intervention test");
            o.setStatut(statut);
            return o;
        }

        private Prestataire buildPrestataire(Long id, boolean actif) {
            Prestataire p = new Prestataire();
            p.setId(id);
            p.setNom("Elec Express");
            p.setSpecialite("ELECTRICITE");
            p.setEmail("elec@express.ma");
            p.setActif(actif);
            return p;
        }

        private Devis buildDevis(Long id, OrdreIntervention ordre, Prestataire p, String statut) {
            Devis d = new Devis();
            d.setId(id);
            d.setOrdreIntervention(ordre);
            d.setPrestataire(p);
            d.setMontant(new BigDecimal("1500.00"));
            d.setStatut(statut);
            return d;
        }
    }

    @Nested
    @WebMvcTest(OrdreInterventionController.class)
    @ContextConfiguration(classes = MaintenanceServiceApplication.class)
    @Import(SecurityConfig.class)
    @DisplayName("Securite RBAC F-16")
    class SecurityRbac {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private OrdreInterventionService service;

        @Test
        @DisplayName("GET /interventions en tant que LOCATAIRE -> Acces refuse (403 Forbidden)")
        void locataire_shouldBeForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/maintenance/interventions")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PROPRIETAIRE : GET /interventions autorise (200 OK) | POST /interventions refuse (403 Forbidden)")
        void proprietaire_canReadButCannotCreateOrdre() throws Exception {
            when(service.listOrdres(null, 0, 20)).thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/v1/maintenance/interventions")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/maintenance/interventions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"bienId\":10,\"titre\":\"Fuite\"}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PROPRIETAIRE : PATCH /devis/{id}/valider -> Validation autorisee (200 OK)")
        void proprietaire_canValidateDevis() throws Exception {
            when(service.validerDevis(20L, true)).thenReturn(
                new DevisDto(20L, 1L, 2L, "Elec Express", new BigDecimal("1500.00"), false, true, "ACCEPTE", LocalDateTime.now())
            );

            mockMvc.perform(patch("/api/v1/maintenance/devis/20/valider")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GESTIONNAIRE : PATCH /devis/{id}/valider sans accord proprio -> Refuse (403 Forbidden)")
        void gestionnaire_cannotValidateDevisDirectly() throws Exception {
            mockMvc.perform(patch("/api/v1/maintenance/devis/20/valider")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("TECHNICIEN : PATCH /interventions/{id}/cloturer -> Cloture autorisee (200 OK)")
        void technicien_canCloseIntervention() throws Exception {
            when(service.cloturer(eq(1L), any())).thenReturn(
                new OrdreInterventionDto(1L, 10L, null, 2L, "Elec Express", "Fuite", null, "TERMINE", new BigDecimal("1200.00"), LocalDateTime.now(), LocalDateTime.now())
            );

            mockMvc.perform(patch("/api/v1/maintenance/interventions/1/cloturer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"coutFinal\":1200.00}")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIEN"))))
                .andExpect(status().isOk());
        }
    }
}
