package com.immogest.ms.maintenanceservice.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.immogest.ms.maintenanceservice.dto.ContratEntretienDto;
import com.immogest.ms.maintenanceservice.dto.ContratEntretienRequest;
import com.immogest.ms.maintenanceservice.entity.ContratEntretien;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.BusinessException;
import com.immogest.ms.maintenanceservice.repository.ContratEntretienRepository;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ContratEntretienServiceTest {

    @Mock
    private ContratEntretienRepository contratRepository;

    @Mock
    private PrestataireRepository prestataireRepository;

    @InjectMocks
    private ContratEntretienService service;

    @Test
    void create_shouldSucceedForActivePrestataire() {
        Prestataire p = activePrestataire(1L, true);
        when(contratRepository.existsByReference("CTR-2026-001")).thenReturn(false);
        when(prestataireRepository.findById(1L)).thenReturn(Optional.of(p));
        when(contratRepository.save(any(ContratEntretien.class))).thenAnswer(inv -> {
            ContratEntretien c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        ContratEntretienDto dto = service.create(new ContratEntretienRequest(
            1L, 42L, "CTR-2026-001",
            LocalDate.now(), LocalDate.now().plusYears(1),
            new BigDecimal("3600.00")
        ));

        assertEquals(10L, dto.id());
        assertEquals("ACTIF", dto.statut());
        assertEquals(42L, dto.bienId());
    }

    @Test
    void create_shouldRejectInactivePrestataire() {
        Prestataire p = activePrestataire(1L, false);
        when(contratRepository.existsByReference("CTR-2026-002")).thenReturn(false);
        when(prestataireRepository.findById(1L)).thenReturn(Optional.of(p));

        assertThrows(BusinessException.class, () -> service.create(new ContratEntretienRequest(
            1L, 42L, "CTR-2026-002",
            LocalDate.now(), LocalDate.now().plusMonths(6),
            new BigDecimal("1500.00")
        )));
    }

    @Test
    void create_shouldRejectEndDateBeforeStartDate() {
        assertThrows(BusinessException.class, () -> service.create(new ContratEntretienRequest(
            1L, 42L, "CTR-2026-003",
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 5, 1),
            new BigDecimal("1500.00")
        )));
    }

    @Test
    void create_shouldRejectDuplicateReference() {
        when(contratRepository.existsByReference("CTR-DUP")).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.create(new ContratEntretienRequest(
            1L, 42L, "CTR-DUP",
            LocalDate.now(), LocalDate.now().plusYears(1),
            new BigDecimal("1500.00")
        )));
    }

    @Test
    void resilier_shouldSetStatutResilie() {
        ContratEntretien c = new ContratEntretien();
        c.setId(7L);
        c.setPrestataire(activePrestataire(1L, true));
        c.setBienId(42L);
        c.setReference("CTR-7");
        c.setDateDebut(LocalDate.now());
        c.setDateFin(LocalDate.now().plusYears(1));
        c.setMontantAnnuel(new BigDecimal("2000.00"));
        c.setStatut("ACTIF");

        when(contratRepository.findById(7L)).thenReturn(Optional.of(c));
        when(contratRepository.save(any(ContratEntretien.class))).thenAnswer(inv -> inv.getArgument(0));

        ContratEntretienDto dto = service.resilier(7L);
        assertEquals("RESILIE", dto.statut());
    }

    private Prestataire activePrestataire(Long id, boolean actif) {
        Prestataire p = new Prestataire();
        p.setId(id);
        p.setNom("Atlas Services");
        p.setSpecialite("ASCENSEUR");
        p.setEmail("contact@atlas.ma");
        p.setActif(actif);
        return p;
    }
}
