package com.immogest.core.ejb;

import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.repository.BienRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PropertyHistoryServiceTest {
    @Test
    void returnsDatedCoreEntriesInDescendingOrderAfterPortfolioCheck() {
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        EntityManager entityManager = mock(EntityManager.class);
        TypedQuery<Bail> leases = mock(TypedQuery.class);
        TypedQuery<EtatDesLieux> inspections = mock(TypedQuery.class);
        Appartement property = new Appartement();
        Bail lease = new Bail();
        lease.setDateDebut(LocalDate.of(2025, 1, 1));
        lease.setReference("B-1");
        EtatDesLieux inspection = new EtatDesLieux();
        inspection.setDateEdl(LocalDate.of(2025, 1, 2));
        inspection.setTypeEdl("ENTREE");
        when(repository.findById(7L)).thenReturn(Optional.of(property));
        when(entityManager.createQuery(anyString(), eq(Bail.class))).thenReturn(leases);
        when(entityManager.createQuery(anyString(), eq(EtatDesLieux.class))).thenReturn(inspections);
        when(leases.setParameter("bienId", 7L)).thenReturn(leases);
        when(inspections.setParameter("bienId", 7L)).thenReturn(inspections);
        when(leases.getResultList()).thenReturn(List.of(lease));
        when(inspections.getResultList()).thenReturn(List.of(inspection));

        var events = new PropertyHistoryService(repository, access, entityManager).coreHistory(7L);

        verify(access).requireDirectPortfolio(property);
        assertEquals(List.of("ETAT_DES_LIEUX", "BAIL"),
                events.stream().map(e -> e.type()).toList());
        assertEquals("B-1", events.get(1).reference());
    }

    @Test
    void rejectsMissingProperty() {
        var service = new PropertyHistoryService(mock(BienRepository.class),
                mock(ManagerAccess.class), mock(EntityManager.class));
        assertThrows(jakarta.persistence.EntityNotFoundException.class,
                () -> service.coreHistory(7L));
    }
}
