package com.immogest.core.ejb;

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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ManagerAccessTest {
    @Test
    void acceptsOnlyTheManagersOwnProperty() {
        EntityManager entityManager = mock(EntityManager.class);
        SessionContext context = mock(SessionContext.class);
        when(context.getCallerPrincipal()).thenReturn(() -> "manager-sub");
        Utilisateur current = manager(7L);
        queryReturns(entityManager, current);
        ManagerAccess access = new ManagerAccess(entityManager, context);

        Appartement own = new Appartement();
        own.setGestionnaire(manager(7L));
        Appartement other = new Appartement();
        other.setGestionnaire(manager(8L));

        assertDoesNotThrow(() -> access.requireDirectPortfolio(own));
        assertThrows(SecurityException.class, () -> access.requireDirectPortfolio(other));
    }

    @SuppressWarnings("unchecked")
    private void queryReturns(EntityManager entityManager, Utilisateur manager) {
        TypedQuery<Utilisateur> query = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(query);
        when(query.setParameter(eq("principal"), any())).thenReturn(query);
        when(query.setMaxResults(1)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(manager));
    }

    private Utilisateur manager(long id) {
        Utilisateur manager = mock(Utilisateur.class);
        when(manager.getId()).thenReturn(id);
        when(manager.getActif()).thenReturn(true);
        when(manager.getRole()).thenReturn("GESTIONNAIRE");
        return manager;
    }
}
