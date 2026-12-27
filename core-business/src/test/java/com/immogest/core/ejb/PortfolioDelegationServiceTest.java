package com.immogest.core.ejb;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.core.dto.DelegationDto;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.DelegationPortefeuille;
import com.immogest.core.entity.JournalAudit;
import com.immogest.core.entity.Utilisateur;
import jakarta.ejb.SessionContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F-35 : Tests de delegation temporaire de portefeuille (1 a 30 jours) et ManagerAccess.
 */
class PortfolioDelegationServiceTest {

    @Test
    void createsAndRevokesValidDelegation() {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_source");

        Utilisateur source = manager(7L, "mgr_source", "Alami", "Nadia");
        Utilisateur target = manager(8L, "mgr_target", "Bennani", "Youssef");

        mockCallerLookup(em, source);
        when(em.find(Utilisateur.class, 7L)).thenReturn(source);
        when(em.find(Utilisateur.class, 8L)).thenReturn(target);
        mockOverlapCount(em, 0L);
        AuditTrailService audit = mock(AuditTrailService.class);

        PortfolioDelegationService service = new PortfolioDelegationService(em, ctx, audit);
        LocalDate start = LocalDate.of(2026, 5, 1);
        LocalDate end = LocalDate.of(2026, 5, 15);

        DelegationDto created = service.createDelegation(7L, 8L, start, end, "Conges");
        assertTrue(created.active());
        assertEquals(7L, created.gestionnaireSourceId());
        assertEquals(8L, created.gestionnaireCibleId());
        verify(em).persist(any(DelegationPortefeuille.class));
        verify(audit).record(eq("mgr_source"), eq("DELEGATION"),
                eq("DELEGATION_PORTEFEUILLE"), any(), anyString());

        DelegationPortefeuille stored = new DelegationPortefeuille();
        stored.setId(50L);
        stored.setGestionnaireSource(source);
        stored.setGestionnaireCible(target);
        stored.setDateDebut(start);
        stored.setDateFin(end);
        stored.setActive(true);
        when(em.find(DelegationPortefeuille.class, 50L)).thenReturn(stored);

        DelegationDto revoked = service.revokeDelegation(50L);
        assertFalse(revoked.active());
        verify(audit, org.mockito.Mockito.times(2)).record(eq("mgr_source"),
                eq("DELEGATION"), eq("DELEGATION_PORTEFEUILLE"), any(), anyString());
        // Revoking twice is refused, not silently accepted.
        assertThrows(IllegalStateException.class, () -> service.revokeDelegation(50L));
    }

    @Test
    void rejectsOverlappingActiveDelegationFromSameSource() {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_source");
        Utilisateur source = manager(7L, "mgr_source", "Alami", "Nadia");
        Utilisateur target = manager(8L, "mgr_target", "Bennani", "Youssef");
        mockCallerLookup(em, source);
        when(em.find(Utilisateur.class, 7L)).thenReturn(source);
        when(em.find(Utilisateur.class, 8L)).thenReturn(target);
        mockOverlapCount(em, 1L);

        PortfolioDelegationService service = new PortfolioDelegationService(em, ctx);
        assertThrows(IllegalStateException.class, () -> service.createDelegation(
                7L, 8L, LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 20), "Overlap"));
    }

    @Test
    void rejectsInactiveTargetManager() {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_source");
        Utilisateur source = manager(7L, "mgr_source", "Alami", "Nadia");
        Utilisateur target = manager(8L, "mgr_target", "Bennani", "Youssef");
        target.setActif(false);
        mockCallerLookup(em, source);
        when(em.find(Utilisateur.class, 7L)).thenReturn(source);
        when(em.find(Utilisateur.class, 8L)).thenReturn(target);

        PortfolioDelegationService service = new PortfolioDelegationService(em, ctx);
        assertThrows(IllegalArgumentException.class, () -> service.createDelegation(
                7L, 8L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10), "Inactive"));
    }

    @Test
    void rejectsDurationOutside1To30DaysOrSameManager() {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        PortfolioDelegationService service = new PortfolioDelegationService(em, ctx);

        LocalDate today = LocalDate.of(2026, 5, 1);
        assertThrows(IllegalArgumentException.class,
                () -> service.createDelegation(7L, 7L, today, today.plusDays(5), "Self"));
        assertThrows(IllegalArgumentException.class,
                () -> service.createDelegation(7L, 8L, today, today, "Zero days"));
        assertThrows(IllegalArgumentException.class,
                () -> service.createDelegation(7L, 8L, today, today.plusDays(31), "Too long"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void managerAccessAllowsDelegatedPortfolio() {
        EntityManager em = mock(EntityManager.class);
        SessionContext ctx = mock(SessionContext.class);
        when(ctx.getCallerPrincipal()).thenReturn(() -> "mgr_target");

        Utilisateur target = manager(8L, "mgr_target", "Bennani", "Youssef");
        Utilisateur source = manager(7L, "mgr_source", "Alami", "Nadia");
        mockCallerLookup(em, target);

        TypedQuery<Long> delegationQuery = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(delegationQuery);
        when(delegationQuery.setParameter(anyString(), any())).thenReturn(delegationQuery);
        when(delegationQuery.getSingleResult()).thenReturn(1L);

        ManagerAccess access = new ManagerAccess(em, ctx);
        Appartement delegatedBien = new Appartement();
        delegatedBien.setGestionnaire(source);

        assertDoesNotThrow(() -> access.requireDirectPortfolio(delegatedBien));
    }

    @SuppressWarnings("unchecked")
    private static void mockOverlapCount(EntityManager em, long count) {
        TypedQuery<Long> query = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.getSingleResult()).thenReturn(count);
    }

    @SuppressWarnings("unchecked")
    private static void mockCallerLookup(EntityManager em, Utilisateur caller) {
        TypedQuery<Utilisateur> query = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(query);
        when(query.setParameter(eq("principal"), any())).thenReturn(query);
        when(query.setMaxResults(1)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(caller));
    }

    private static Utilisateur manager(long id, String login, String nom, String prenom) {
        Utilisateur u = new Utilisateur();
        try {
            var idField = Utilisateur.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(u, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        u.setLogin(login);
        u.setClerkId(login);
        u.setNom(nom);
        u.setPrenom(prenom);
        u.setRole("GESTIONNAIRE");
        u.setActif(true);
        return u;
    }
}
