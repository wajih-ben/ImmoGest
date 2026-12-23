package com.immogest.core.ejb;

import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.entity.MandatGestion;
import com.immogest.core.entity.Proprietaire;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class OwnerMandateServiceTest {
    @Test
    void createsOwnerAndLinkedMandateInOneFlow() {
        EntityManager entityManager = mock(EntityManager.class);
        OwnerMandateService service = new OwnerMandateService(entityManager);
        service.createOwnerWithMandate(request(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)));

        ArgumentCaptor<Proprietaire> ownerCaptor = ArgumentCaptor.forClass(Proprietaire.class);
        ArgumentCaptor<MandatGestion> mandateCaptor = ArgumentCaptor.forClass(MandatGestion.class);
        InOrder order = inOrder(entityManager);
        order.verify(entityManager).persist(ownerCaptor.capture());
        order.verify(entityManager).persist(mandateCaptor.capture());
        order.verify(entityManager).flush();
        assertSame(ownerCaptor.getValue(), mandateCaptor.getValue().getProprietaire());
        assertEquals("owner@example.com", ownerCaptor.getValue().getEmail());
        assertEquals("MANDAT-1", mandateCaptor.getValue().getReference());
    }

    @Test
    void rejectsInvalidDatesBeforePersistingAnything() {
        EntityManager entityManager = mock(EntityManager.class);
        OwnerMandateService service = new OwnerMandateService(entityManager);

        assertThrows(IllegalArgumentException.class,
                () -> service.createOwnerWithMandate(request(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1))));
        verifyNoInteractions(entityManager);
    }

    private OwnerMandateCreateRequest request(LocalDate start, LocalDate end) {
        return new OwnerMandateCreateRequest(
                "Owner", "Example", "OWNER@EXAMPLE.COM", null, null, null,
                "MANDAT-1", new BigDecimal("7.50"), start, end);
    }
}
