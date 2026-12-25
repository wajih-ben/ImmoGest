package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.immogest.ms.maintenanceservice.dto.DevisDto;
import com.immogest.ms.maintenanceservice.dto.DevisRequest;
import com.immogest.ms.maintenanceservice.dto.DiagnosticEligibilityDto;
import com.immogest.ms.maintenanceservice.entity.AlerteDiagnostic;
import com.immogest.ms.maintenanceservice.entity.Devis;
import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.event.MaintenanceEventPublisher;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.repository.AlerteDiagnosticRepository;
import com.immogest.ms.maintenanceservice.repository.DevisRepository;
import com.immogest.ms.maintenanceservice.repository.OrdreInterventionRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import com.immogest.ms.maintenanceservice.service.DiagnosticService;
import com.immogest.ms.maintenanceservice.service.OrdreInterventionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith({MockitoExtension.class, FeatureReportExtension.class})
@DisplayName("RM-04 : Devis > 5000 MAD et Diagnostics obligatoires expires")
class RM04Test {

    @Mock
    private OrdreInterventionRepository ordreRepository;

    @Mock
    private DevisRepository devisRepository;

    @Mock
    private PrestataireRepository prestataireRepository;

    @Mock
    private AlerteDiagnosticRepository diagnosticRepository;

    @Mock
    private MaintenanceEventPublisher eventPublisher;

    @InjectMocks
    private OrdreInterventionService ordreService;

    @InjectMocks
    private DiagnosticService diagnosticService;

    @Test
    @DisplayName("RM-04 : Devis > 5000 MAD -> Passe en ATTENTE_ACCORD_PROPRIO et publie DevisEleveSoumis")
    void devisSuperieur5000_shouldRequireOwnerApprovalAndPublishAlert() {
        OrdreIntervention ordre = buildOrdre(1L, "CREE");
        Prestataire p = buildPrestataire(2L);
        when(ordreRepository.findById(1L)).thenReturn(Optional.of(ordre));
        when(prestataireRepository.findById(2L)).thenReturn(Optional.of(p));
        when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));
        when(devisRepository.save(any(Devis.class))).thenAnswer(inv -> {
            Devis d = inv.getArgument(0);
            d.setId(30L);
            return d;
        });

        DevisDto dto = ordreService.soumettreDevis(1L, new DevisRequest(2L, new BigDecimal("6500.00"), false));

        assertEquals("SOUMIS", dto.statut());
        assertEquals("ATTENTE_ACCORD_PROPRIO", ordre.getStatut());
        verify(eventPublisher).publishDevisEleveSoumis(30L, 1L, 10L, new BigDecimal("6500.00"));
    }

    @Test
    @DisplayName("RM-04 : Validation devis > 5000 MAD sans accord proprietaire -> Bloque (BusinessException)")
    void devisSuperieur5000_shouldRejectWithoutOwnerApproval() {
        OrdreIntervention ordre = buildOrdre(1L, "ATTENTE_ACCORD_PROPRIO");
        Devis d1 = buildDevis(30L, ordre, buildPrestataire(2L), "6500.00", false);
        Devis concurrent = buildDevis(31L, ordre, buildPrestataire(3L), "6100.00", true);

        when(devisRepository.findById(30L)).thenReturn(Optional.of(d1));
        when(devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(1L)).thenReturn(List.of(d1, concurrent));

        assertThrows(BusinessException.class, () -> ordreService.validerDevis(30L, false));
    }

    @Test
    @DisplayName("RM-04 : Validation devis > 5000 MAD sans devis concurrent -> Bloque (BusinessException)")
    void devisSuperieur5000_shouldRejectWithoutConcurrentQuote() {
        OrdreIntervention ordre = buildOrdre(1L, "ATTENTE_ACCORD_PROPRIO");
        Devis d1 = buildDevis(30L, ordre, buildPrestataire(2L), "6500.00", false);

        when(devisRepository.findById(30L)).thenReturn(Optional.of(d1));
        when(devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(1L)).thenReturn(List.of(d1));

        assertThrows(BusinessException.class, () -> ordreService.validerDevis(30L, true));
    }

    @Test
    @DisplayName("RM-04 : Validation devis > 5000 MAD avec proprio + devis concurrent -> ACCEPTE et ordre EN_COURS")
    void devisSuperieur5000_shouldSucceedWithOwnerAndConcurrentQuote() {
        OrdreIntervention ordre = buildOrdre(1L, "ATTENTE_ACCORD_PROPRIO");
        Devis d1 = buildDevis(30L, ordre, buildPrestataire(2L), "6500.00", false);
        Devis concurrent = buildDevis(31L, ordre, buildPrestataire(3L), "6100.00", true);

        when(devisRepository.findById(30L)).thenReturn(Optional.of(d1));
        when(devisRepository.findByOrdreInterventionIdOrderByDateDevisDesc(1L)).thenReturn(List.of(d1, concurrent));
        when(devisRepository.save(any(Devis.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ordreRepository.save(any(OrdreIntervention.class))).thenAnswer(inv -> inv.getArgument(0));

        DevisDto result = ordreService.validerDevis(30L, true);

        assertEquals("ACCEPTE", result.statut());
        assertTrue(result.valideProprietaire());
        assertEquals("EN_COURS", ordre.getStatut());
    }

    @Test
    @DisplayName("RM-04 : Bien avec diagnostic obligatoire expire -> eligibleLocation=false (location bloquee)")
    void bienAvecDiagnosticExpire_cannotBeRented() {
        AlerteDiagnostic gazExpire = new AlerteDiagnostic();
        gazExpire.setBienId(10L);
        gazExpire.setTypeDiagnostic("GAZ");
        gazExpire.setDateExpiration(LocalDate.now().minusDays(1));
        gazExpire.setBloquantLocation(true);

        when(diagnosticRepository.findByBienIdOrderByDateExpirationAsc(10L)).thenReturn(List.of(gazExpire));

        DiagnosticEligibilityDto eligibility = diagnosticService.verifierEligibiliteLocation(10L);

        assertFalse(eligibility.eligibleLocation());
        assertEquals(List.of("GAZ"), eligibility.diagnosticsExpires());
    }

    @Test
    @DisplayName("RM-04 : Bien avec tous diagnostics valides -> eligibleLocation=true (location autorisee)")
    void bienAvecDiagnosticsValides_canBeRented() {
        AlerteDiagnostic dpeValide = new AlerteDiagnostic();
        dpeValide.setBienId(10L);
        dpeValide.setTypeDiagnostic("DPE");
        dpeValide.setDateExpiration(LocalDate.now().plusYears(3));
        dpeValide.setBloquantLocation(true);

        when(diagnosticRepository.findByBienIdOrderByDateExpirationAsc(10L)).thenReturn(List.of(dpeValide));

        DiagnosticEligibilityDto eligibility = diagnosticService.verifierEligibiliteLocation(10L);

        assertTrue(eligibility.eligibleLocation());
        assertTrue(eligibility.diagnosticsExpires().isEmpty());
    }

    private OrdreIntervention buildOrdre(Long id, String statut) {
        OrdreIntervention o = new OrdreIntervention();
        o.setId(id);
        o.setBienId(10L);
        o.setTitre("Toiture");
        o.setStatut(statut);
        return o;
    }

    private Prestataire buildPrestataire(Long id) {
        Prestataire p = new Prestataire();
        p.setId(id);
        p.setNom("Prestataire " + id);
        p.setSpecialite("BATIMENT");
        p.setEmail("p" + id + "@test.ma");
        p.setActif(true);
        return p;
    }

    private Devis buildDevis(Long id, OrdreIntervention ordre, Prestataire p, String montant, boolean concurrent) {
        Devis d = new Devis();
        d.setId(id);
        d.setOrdreIntervention(ordre);
        d.setPrestataire(p);
        d.setMontant(new BigDecimal(montant));
        d.setEstConcurrent(concurrent);
        d.setStatut("SOUMIS");
        return d;
    }
}
