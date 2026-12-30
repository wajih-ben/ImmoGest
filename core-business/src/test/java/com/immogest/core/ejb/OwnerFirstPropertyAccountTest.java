package com.immogest.core.ejb;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.core.dto.OwnerPortfolioCreateRequest;
import com.immogest.core.dto.OwnerPortfolioCreatedDto;
import com.immogest.core.entity.Utilisateur;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OwnerFirstPropertyAccountTest {
    @Test
    void existingOwnerAccountUsesItsIdentityInTheAtomicFirstPropertyFlow() {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        Utilisateur manager = new Utilisateur();
        Utilisateur account = new Utilisateur();
        account.setRole("PROPRIETAIRE");
        account.setActif(true);
        account.setNom("Owner");
        account.setPrenom("Existing");
        account.setEmail("existing@example.com");
        when(access.current()).thenReturn(manager);
        when(em.find(Utilisateur.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(account);
        @SuppressWarnings("unchecked")
        TypedQuery<Long> count = mock(TypedQuery.class);
        when(em.createQuery(any(String.class), eq(Long.class))).thenReturn(count);
        when(count.setParameter(eq("accountId"), eq(7L))).thenReturn(count);
        when(count.setParameter(eq("email"), eq("existing@example.com"))).thenReturn(count);
        when(count.getSingleResult()).thenReturn(0L);
        OwnerMandateService service = spy(new OwnerMandateService(em, access));
        OwnerPortfolioCreatedDto created = new OwnerPortfolioCreatedDto(11L, 12L, 13L);
        doReturn(created).when(service).createOwnerWithFirstProperty(any());
        BienCreateRequest property = new BienCreateRequest("BIEN-1", "APPARTEMENT",
                null, null, null, null, "Rue", "Rabat", null, null,
                new BigDecimal("60"), 2, new BigDecimal("5000"), BigDecimal.ZERO,
                null, null, null, null, null, null, null);
        MandateTermsRequest terms = new MandateTermsRequest("MAND-1", new BigDecimal("7.5"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));

        assertEquals(created, service.createFirstPropertyForAccount(7L, terms, property));

        ArgumentCaptor<OwnerPortfolioCreateRequest> request = ArgumentCaptor.forClass(OwnerPortfolioCreateRequest.class);
        verify(service).createOwnerWithFirstProperty(request.capture());
        assertEquals("existing@example.com", request.getValue().owner().email());
        assertEquals("Owner", request.getValue().owner().nom());
        assertEquals("MAND-1", request.getValue().owner().mandatReference());
    }

    @Test
    void rejectsInactiveOwnerAccounts() {
        EntityManager em = mock(EntityManager.class);
        ManagerAccess access = mock(ManagerAccess.class);
        when(access.current()).thenReturn(new Utilisateur());
        Utilisateur account = new Utilisateur();
        account.setRole("PROPRIETAIRE");
        account.setActif(false);
        when(em.find(Utilisateur.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(account);

        assertThrows(IllegalArgumentException.class, () -> new OwnerMandateService(em, access)
                .createFirstPropertyForAccount(7L, mock(MandateTermsRequest.class), mock(BienCreateRequest.class)));
    }
}
