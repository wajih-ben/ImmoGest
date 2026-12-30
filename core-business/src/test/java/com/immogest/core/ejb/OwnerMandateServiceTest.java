package com.immogest.core.ejb;

import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.entity.MandatGestion;
import com.immogest.core.entity.Proprietaire;
import com.immogest.core.entity.Utilisateur;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OwnerMandateServiceTest {
    @Test
    void createsOwnerAndLinkedMandateInOneFlow() {
        EntityManager entityManager = mock(EntityManager.class);
        ownerAccountLookup(entityManager, List.of());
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
    void linksExistingActiveOwnerAccountWhenEmailMatches() {
        EntityManager entityManager = mock(EntityManager.class);
        Utilisateur account = new Utilisateur();
        account.setRole("PROPRIETAIRE");
        account.setActif(true);
        ownerAccountLookup(entityManager, List.of(account));
        OwnerMandateService service = new OwnerMandateService(entityManager);

        service.createOwnerWithMandate(request(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)));

        ArgumentCaptor<Proprietaire> ownerCaptor = ArgumentCaptor.forClass(Proprietaire.class);
        verify(entityManager).persist(ownerCaptor.capture());
        assertSame(account, ownerCaptor.getValue().getUtilisateur());
    }

    @Test
    void rejectsAnInactiveAccountWithTheSameEmail() {
        EntityManager entityManager = mock(EntityManager.class);
        Utilisateur account = new Utilisateur();
        account.setRole("PROPRIETAIRE");
        account.setActif(false);
        ownerAccountLookup(entityManager, List.of(account));

        assertThrows(IllegalStateException.class, () -> new OwnerMandateService(entityManager)
                .createOwnerWithMandate(request(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1))));
        org.mockito.Mockito.verify(entityManager, org.mockito.Mockito.never()).persist(org.mockito.ArgumentMatchers.any());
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

    private static void ownerAccountLookup(EntityManager entityManager, List<Utilisateur> accounts) {
        @SuppressWarnings("unchecked")
        TypedQuery<Utilisateur> query = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(query);
        when(query.setParameter(eq("email"), anyString())).thenReturn(query);
        when(query.setLockMode(LockModeType.PESSIMISTIC_WRITE)).thenReturn(query);
        when(query.setMaxResults(1)).thenReturn(query);
        when(query.getResultList()).thenReturn(accounts);
    }
}
