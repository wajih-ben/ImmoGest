package com.immogest.core.ejb;

import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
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
        if (bien == null || bien.getGestionnaire() == null) {
            throw new SecurityException("Property outside manager portfolio");
        }
        Utilisateur caller = current();
        if (Objects.equals(bien.getGestionnaire().getId(), caller.getId())) {
            return;
        }
        TypedQuery<Long> delegationQuery = entityManager.createQuery(
                "SELECT COUNT(d) FROM DelegationPortefeuille d "
                        + "WHERE d.gestionnaireSource.id = :sourceId "
                        + "AND d.gestionnaireCible.id = :cibleId "
                        + "AND d.active = true "
                        + "AND :today BETWEEN d.dateDebut AND d.dateFin",
                Long.class);
        if (delegationQuery != null) {
            Long activeCount = delegationQuery
                    .setParameter("sourceId", bien.getGestionnaire().getId())
                    .setParameter("cibleId", caller.getId())
                    .setParameter("today", LocalDate.now())
                    .getSingleResult();
            if (activeCount != null && activeCount > 0L) {
                return;
            }
        }
        throw new SecurityException("Property outside manager portfolio");
    }
}
