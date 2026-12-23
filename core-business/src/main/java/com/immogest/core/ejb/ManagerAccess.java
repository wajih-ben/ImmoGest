package com.immogest.core.ejb;

import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.Objects;

/** Resolves the logged-in manager and checks direct portfolio ownership. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
public class ManagerAccess {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    public ManagerAccess() {
    }

    ManagerAccess(EntityManager entityManager, SessionContext sessionContext) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
    }

    public Utilisateur current() {
        String principal = sessionContext.getCallerPrincipal().getName();
        if (principal == null || principal.isBlank()) {
            throw new SecurityException("Caller identity is missing");
        }
        List<Utilisateur> users = entityManager.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.keycloakId = :principal", Utilisateur.class)
                .setParameter("principal", principal).setMaxResults(1).getResultList();
        if (users.isEmpty()) {
            users = entityManager.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.login = :principal", Utilisateur.class)
                    .setParameter("principal", principal).setMaxResults(1).getResultList();
        }
        if (users.isEmpty() || !Boolean.TRUE.equals(users.get(0).getActif())
                || !"GESTIONNAIRE".equals(users.get(0).getRole())) {
            throw new SecurityException("No active manager profile for caller");
        }
        return users.get(0);
    }

    public void requireDirectPortfolio(Bien bien) {
        if (!Objects.equals(bien.getGestionnaire().getId(), current().getId())) {
            // E4's delegation service will extend this check when its contract is available.
            throw new SecurityException("Property outside manager portfolio");
        }
    }
}
