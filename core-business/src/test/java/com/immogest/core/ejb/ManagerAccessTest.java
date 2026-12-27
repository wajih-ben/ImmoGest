package com.immogest.core.ejb;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Utilisateur;
import jakarta.ejb.SessionContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** S-07 : portefeuille du gestionnaire, refus journalise, delegation, ADMIN. */
class ManagerAccessTest {

    @Test
    void ownPropertyIsAcceptedWithoutAudit() {
        Fixture f = fixture(manager(7L, "GESTIONNAIRE"), 0L);
        Appartement own = propertyOf(manager(7L, "GESTIONNAIRE"));

        assertDoesNotThrow(() -> f.access().requireDirectPortfolio(own));
        verify(f.audit(), never()).record(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void otherManagersPropertyIsRefusedAndJournalised() {
        Fixture f = fixture(manager(7L, "GESTIONNAIRE"), 0L);
        Appartement other = propertyOf(manager(8L, "GESTIONNAIRE"));

        assertThrows(SecurityException.class, () -> f.access().requireDirectPortfolio(other));
        verify(f.audit()).record(eq("manager-sub"), eq("ACCES_REFUSE"), eq("BIEN"),
                isNull(), contains("S-07"));
    }

    @Test
    void delegatedPortfolioIsAccepted() {
        Fixture f = fixture(manager(7L, "GESTIONNAIRE"), 1L);
        Appartement delegated = propertyOf(manager(8L, "GESTIONNAIRE"));

        assertDoesNotThrow(() -> f.access().requireDirectPortfolio(delegated));
        verify(f.audit(), never()).record(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void expiredOrRevokedDelegationIsRefusedAndJournalised() {
        // ManagerAccess re-reads active delegations covering today on every
        // call: an expired or revoked delegation yields count 0 (S-07).
        Fixture f = fixture(manager(7L, "GESTIONNAIRE"), 0L);
        Appartement delegated = propertyOf(manager(8L, "GESTIONNAIRE"));

        assertThrows(SecurityException.class, () -> f.access().requireDirectPortfolio(delegated));
        verify(f.audit()).record(eq("manager-sub"), eq("ACCES_REFUSE"), eq("BIEN"),
                isNull(), contains("S-07"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void accessibleManagerIdsIncludeOwnAndDelegatingSources() {
        EntityManager entityManager = mock(EntityManager.class);
        SessionContext context = mock(SessionContext.class);
        when(context.getCallerPrincipal()).thenReturn(() -> "manager-sub");
        Utilisateur caller = manager(7L, "GESTIONNAIRE");

        TypedQuery<Utilisateur> userQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(userQuery);
        when(userQuery.setParameter(eq("principal"), any())).thenReturn(userQuery);
        when(userQuery.setMaxResults(1)).thenReturn(userQuery);
        when(userQuery.getResultList()).thenReturn(List.of(caller));

        TypedQuery<Long> delegationQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(delegationQuery);
        when(delegationQuery.setParameter(anyString(), any())).thenReturn(delegationQuery);
        when(delegationQuery.getResultList()).thenReturn(List.of(8L, 9L));

        ManagerAccess access = new ManagerAccess(entityManager, context, mock(AuditTrailService.class));
        org.junit.jupiter.api.Assertions.assertEquals(List.of(7L, 8L, 9L),
                access.accessibleManagerIds());
    }

    @Test
    void adminIsNotBlockedByPortfolioRule() {
        Fixture f = fixture(manager(1L, "ADMIN"), 0L);
        Appartement other = propertyOf(manager(8L, "GESTIONNAIRE"));

        assertDoesNotThrow(() -> f.access().requireDirectPortfolio(other));
        verify(f.audit(), never()).record(anyString(), anyString(), anyString(), any(), anyString());
    }

    private record Fixture(ManagerAccess access, AuditTrailService audit) {
    }

    @SuppressWarnings("unchecked")
    private Fixture fixture(Utilisateur caller, long activeDelegations) {
        EntityManager entityManager = mock(EntityManager.class);
        SessionContext context = mock(SessionContext.class);
        AuditTrailService audit = mock(AuditTrailService.class);
        when(context.getCallerPrincipal()).thenReturn(() -> "manager-sub");

        TypedQuery<Utilisateur> userQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(userQuery);
        when(userQuery.setParameter(eq("principal"), any())).thenReturn(userQuery);
        when(userQuery.setMaxResults(1)).thenReturn(userQuery);
        when(userQuery.getResultList()).thenReturn(List.of(caller));

        TypedQuery<Long> delegationQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(delegationQuery);
        when(delegationQuery.setParameter(anyString(), any())).thenReturn(delegationQuery);
        when(delegationQuery.getSingleResult()).thenReturn(activeDelegations);

        return new Fixture(new ManagerAccess(entityManager, context, audit), audit);
    }

    private Appartement propertyOf(Utilisateur gestionnaire) {
        Appartement bien = new Appartement();
        bien.setGestionnaire(gestionnaire);
        return bien;
    }

    private Utilisateur manager(long id, String role) {
        Utilisateur manager = mock(Utilisateur.class);
        when(manager.getId()).thenReturn(id);
        when(manager.getActif()).thenReturn(true);
        when(manager.getRole()).thenReturn(role);
        return manager;
    }
}
