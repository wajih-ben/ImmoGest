package com.immogest.core.ejb;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Resolves the logged-in manager and checks direct portfolio ownership (S-07).
 *
 * <p>Un gestionnaire n'accede qu'aux biens de son portefeuille ou delegues ;
 * tout refus est journalise durablement (ACCES_REFUSE, transaction separee)
 * avant de lever l'exception qui devient un 403. S-07 ne restreint que le
 * gestionnaire : un ADMIN actif n'est pas bloque par ce controle (les
 * services appelants actuels restent, eux, reserves au GESTIONNAIRE).</p>
 */
@Stateless
@RolesAllowed({"ADMIN", "GESTIONNAIRE"})
public class ManagerAccess {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    @EJB
    private AuditTrailService auditTrail;

    public ManagerAccess() {
    }

    ManagerAccess(EntityManager entityManager, SessionContext sessionContext) {
        this(entityManager, sessionContext, null);
    }

    ManagerAccess(EntityManager entityManager, SessionContext sessionContext, AuditTrailService auditTrail) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
        this.auditTrail = auditTrail;
    }

    public Utilisateur current() {
        Utilisateur caller = resolveActiveProfile();
        if (!"GESTIONNAIRE".equals(caller.getRole())) {
            throw new SecurityException("No active manager profile for caller");
        }
        return caller;
    }

    /**
     * 0.79: manager ids whose portfolios the caller may see today: their
     * own, plus every source manager with an active delegation to them
     * covering today. Revocation or expiry removes the source immediately
     * because the delegation row is re-read on every call.
     */
    public List<Long> accessibleManagerIds() {
        Utilisateur caller = current();
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        ids.add(caller.getId());
        ids.addAll(entityManager.createQuery(
                        "SELECT d.gestionnaireSource.id FROM DelegationPortefeuille d "
                                + "WHERE d.gestionnaireCible.id = :cibleId "
                                + "AND d.active = true "
                                + "AND :today BETWEEN d.dateDebut AND d.dateFin",
                        Long.class)
                .setParameter("cibleId", caller.getId())
                .setParameter("today", LocalDate.now())
                .getResultList());
        return List.copyOf(ids);
    }

    private Utilisateur resolveActiveProfile() {
        String principal = principalName();
        if (principal == null || principal.isBlank()) {
            throw new SecurityException("Caller identity is missing");
        }
        List<Utilisateur> users = entityManager.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.clerkId = :principal", Utilisateur.class)
                .setParameter("principal", principal).setMaxResults(1).getResultList();
        if (users.isEmpty()) {
            users = entityManager.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.login = :principal", Utilisateur.class)
                    .setParameter("principal", principal).setMaxResults(1).getResultList();
        }
        if (users.isEmpty() || !Boolean.TRUE.equals(users.get(0).getActif())) {
            throw new SecurityException("No active manager profile for caller");
        }
        return users.get(0);
    }

    public void requireDirectPortfolio(Bien bien) {
        if (bien == null || bien.getGestionnaire() == null) {
            throw denied(bien, "Property outside manager portfolio");
        }
        Utilisateur caller;
        try {
            caller = resolveActiveProfile();
        } catch (SecurityException ex) {
            throw denied(bien, ex.getMessage());
        }
        if ("ADMIN".equals(caller.getRole())) {
            return;
        }
        if (!"GESTIONNAIRE".equals(caller.getRole())) {
            throw denied(bien, "No active manager profile for caller");
        }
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
        throw denied(bien, "Property outside manager portfolio");
    }

    /** Journalise le refus en transaction separee, puis renvoie l'exception a lever (403). */
    private SecurityException denied(Bien bien, String message) {
        SecurityException refusal = new SecurityException(message);
        if (auditTrail != null) {
            try {
                auditTrail.record(principalName(), "ACCES_REFUSE", "BIEN",
                        bien == null ? null : bien.getId(),
                        "S-07: " + message);
            } catch (RuntimeException auditFailure) {
                // Le refus reste un 403 ; l'echec d'audit est attache, pas masque.
                refusal.addSuppressed(auditFailure);
            }
        }
        return refusal;
    }

    private String principalName() {
        if (sessionContext == null || sessionContext.getCallerPrincipal() == null) {
            return null;
        }
        return sessionContext.getCallerPrincipal().getName();
    }
}
