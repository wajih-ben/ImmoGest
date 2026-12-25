package com.immogest.core.ejb;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.BienUpdateRequest;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Proprietaire;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.repository.BienRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BienManagementServiceTest {
    @Test
    void createAssignsTheAuthenticatedManagerAndMapsTheSubtype() {
        EntityManager entityManager = mock(EntityManager.class);
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        Utilisateur manager = mock(Utilisateur.class);
        when(access.current()).thenReturn(manager);
        when(manager.getId()).thenReturn(1L);
        Proprietaire owner = mock(Proprietaire.class);
        when(entityManager.find(Proprietaire.class, 10L)).thenReturn(owner);
        when(repository.findByReference("APT-1")).thenReturn(Optional.empty());
        when(repository.ownerHasAnyProperty(10L)).thenReturn(true);

        BienManagementService service = new BienManagementService(entityManager, repository, access);
        service.create(new BienCreateRequest(
                "APT-1", "APPARTEMENT", 10L, null, null, null,
                "1 rue", "Meknes", "Hamria", "50000", new BigDecimal("60"), 2,
                new BigDecimal("4000"), BigDecimal.ZERO, 3, true, false,
                null, null, null, null));

        ArgumentCaptor<Bien> created = ArgumentCaptor.forClass(Bien.class);
        verify(repository).persist(created.capture());
        assertEquals(Appartement.class, created.getValue().getClass());
        assertSame(manager, created.getValue().getGestionnaire());
        assertSame(owner, created.getValue().getProprietaire());
        assertEquals("Meknes", created.getValue().getAdresse().getVille());
        assertEquals(3, ((Appartement) created.getValue()).getEtage());
    }

    @Test
    void rejectsChangesOutsideTheManagersPortfolio() {
        EntityManager entityManager = mock(EntityManager.class);
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        Appartement bien = new Appartement();
        when(repository.findById(42L)).thenReturn(Optional.of(bien));
        doThrow(new SecurityException("Outside portfolio")).when(access).requireDirectPortfolio(bien);

        BienManagementService service = new BienManagementService(entityManager, repository, access);
        assertThrows(SecurityException.class, () -> service.archive(42L, 0));
        assertEquals("DISPONIBLE", bien.getStatut());
    }

    @Test
    void rejectsInvalidAmountsBeforeWriting() {
        BienRepository repository = mock(BienRepository.class);
        BienManagementService service = new BienManagementService(
                mock(EntityManager.class), repository, mock(ManagerAccess.class));
        BienUpdateRequest request = new BienUpdateRequest(
                "1 rue", "Meknes", null, null, new BigDecimal("40"), 2,
                new BigDecimal("4000"), new BigDecimal("-1"), 0);

        assertThrows(IllegalArgumentException.class, () -> service.update(42L, request));
        verify(repository, never()).findById(anyLong());
    }

}
