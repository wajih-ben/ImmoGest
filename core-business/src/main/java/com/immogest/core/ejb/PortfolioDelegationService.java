package com.immogest.core.ejb;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.core.dto.DelegationDto;
import com.immogest.core.entity.DelegationPortefeuille;
import com.immogest.core.entity.JournalAudit;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * F-35 : Delegation temporaire de portefeuille entre gestionnaires (1 a 30 jours).
 */
@Stateless
@RolesAllowed({"ADMIN", "GESTIONNAIRE"})
public class PortfolioDelegationService {

    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 30;

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    @EJB
    private AuditTrailService auditTrail;

    public PortfolioDelegationService() {
    }

    PortfolioDelegationService(EntityManager entityManager, SessionContext sessionContext) {
        this(entityManager, sessionContext, null);
    }

    PortfolioDelegationService(EntityManager entityManager, SessionContext sessionContext,
                               AuditTrailService auditTrail) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
        this.auditTrail = auditTrail;
    }

    public DelegationDto createDelegation(
            long sourceManagerId,
            long targetManagerId,
            LocalDate dateDebut,
            LocalDate dateFin,
            String motif
    ) {
        if (sourceManagerId <= 0 || targetManagerId <= 0) {
            throw new IllegalArgumentException("Identifiants gestionnaires invalides");
        }
        if (sourceManagerId == targetManagerId) {
            throw new IllegalArgumentException("Le gestionnaire source et cible doivent etre differents");
        }
        if (dateDebut == null || dateFin == null) {
            throw new IllegalArgumentException("Les dates de debut et de fin sont obligatoires");
        }
        long durationDays = ChronoUnit.DAYS.between(dateDebut, dateFin);
        if (durationDays < MIN_DAYS || durationDays > MAX_DAYS) {
            throw new IllegalArgumentException(
                    "La duree de delegation doit etre comprise entre 1 et 30 jours");
        }

        Utilisateur caller = resolveCaller();
        if (!"ADMIN".equals(caller.getRole()) && !Objects.equals(caller.getId(), sourceManagerId)) {
            throw new SecurityException("Un gestionnaire ne peut deleguer que son propre portefeuille");
        }

        Utilisateur source = requireActiveManager(sourceManagerId);
        Utilisateur target = requireActiveManager(targetManagerId);

        // 0.78: one portfolio cannot be delegated to two managers at once.
        // Overlapping active delegations from the same source are refused;
        // a delegate may still cover several different sources.
        Long overlaps = entityManager.createQuery(
                        "SELECT COUNT(d) FROM DelegationPortefeuille d "
                                + "WHERE d.gestionnaireSource.id = :sourceId "
                                + "AND d.active = true "
                                + "AND d.dateDebut <= :dateFin AND d.dateFin >= :dateDebut",
                        Long.class)
                .setParameter("sourceId", sourceManagerId)
                .setParameter("dateDebut", dateDebut)
                .setParameter("dateFin", dateFin)
                .getSingleResult();
        if (overlaps != null && overlaps > 0L) {
            throw new IllegalStateException(
                    "Une delegation active chevauche deja cette periode pour ce gestionnaire");
        }

        DelegationPortefeuille delegation = new DelegationPortefeuille();
        delegation.setGestionnaireSource(source);
        delegation.setGestionnaireCible(target);
        delegation.setDateDebut(dateDebut);
        delegation.setDateFin(dateFin);
        delegation.setMotif(motif == null || motif.isBlank() ? null : motif.trim());
        delegation.setActive(Boolean.TRUE);

        entityManager.persist(delegation);
        entityManager.flush();
        recordAudit(caller.getLogin(), delegation.getId(),
                "Delegation " + source.getLogin() + " -> " + target.getLogin()
                        + " (" + dateDebut + " .. " + dateFin + ")");
        return toDto(delegation);
    }

    public DelegationDto revokeDelegation(long delegationId) {
        if (delegationId <= 0) {
            throw new IllegalArgumentException("Identifiant delegation invalide");
        }
        Utilisateur caller = resolveCaller();
        DelegationPortefeuille delegation = entityManager.find(DelegationPortefeuille.class, delegationId);
        if (delegation == null) {
            throw new EntityNotFoundException("Delegation introuvable : " + delegationId);
        }
        if (!"ADMIN".equals(caller.getRole())
                && !Objects.equals(caller.getId(), delegation.getGestionnaireSource().getId())) {
            throw new SecurityException("Seul le gestionnaire source ou un admin peut revoquer");
        }
        if (!Boolean.TRUE.equals(delegation.getActive())) {
            throw new IllegalStateException("Delegation deja revoquee : " + delegationId);
        }
        delegation.setActive(Boolean.FALSE);
        recordAudit(caller.getLogin(), delegation.getId(), "Revocation delegation #" + delegationId);
        return toDto(delegation);
    }

    public List<DelegationDto> listDelegations() {
        Utilisateur caller = resolveCaller();
        List<DelegationPortefeuille> rows;
        if ("ADMIN".equals(caller.getRole())) {
            rows = entityManager.createQuery(
                            "SELECT d FROM DelegationPortefeuille d "
                                    + "JOIN FETCH d.gestionnaireSource "
                                    + "JOIN FETCH d.gestionnaireCible "
                                    + "ORDER BY d.dateDebut DESC, d.id DESC",
                            DelegationPortefeuille.class)
                    .getResultList();
        } else {
            rows = entityManager.createQuery(
                            "SELECT d FROM DelegationPortefeuille d "
                                    + "JOIN FETCH d.gestionnaireSource "
                                    + "JOIN FETCH d.gestionnaireCible "
                                    + "WHERE d.gestionnaireSource.id = :uid OR d.gestionnaireCible.id = :uid "
                                    + "ORDER BY d.dateDebut DESC, d.id DESC",
                            DelegationPortefeuille.class)
                    .setParameter("uid", caller.getId())
                    .getResultList();
        }
        return rows.stream().map(PortfolioDelegationService::toDto).toList();
    }

    public List<Utilisateur> listActiveManagers() {
        return entityManager.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.actif = true AND u.role = 'GESTIONNAIRE' "
                                + "ORDER BY u.nom ASC, u.prenom ASC",
                        Utilisateur.class)
                .getResultList();
    }

    private Utilisateur requireActiveManager(long id) {
        Utilisateur user = entityManager.find(Utilisateur.class, id);
        if (user == null) {
            throw new EntityNotFoundException("Gestionnaire introuvable : " + id);
        }
        if (!Boolean.TRUE.equals(user.getActif()) || !"GESTIONNAIRE".equals(user.getRole())) {
            throw new IllegalArgumentException("L'utilisateur #" + id + " n'est pas un gestionnaire actif");
        }
        return user;
    }

    private Utilisateur resolveCaller() {
        String principal = sessionContext != null && sessionContext.getCallerPrincipal() != null
                ? sessionContext.getCallerPrincipal().getName()
                : null;
        if (principal == null || principal.isBlank()) {
            throw new SecurityException("Caller identity is missing");
        }
        List<Utilisateur> users = entityManager.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.clerkId = :principal", Utilisateur.class)
                .setParameter("principal", principal)
                .setMaxResults(1)
                .getResultList();
        if (users.isEmpty()) {
            users = entityManager.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.login = :principal", Utilisateur.class)
                    .setParameter("principal", principal)
                    .setMaxResults(1)
                    .getResultList();
        }
        if (users.isEmpty() || !Boolean.TRUE.equals(users.get(0).getActif())
                || (!"ADMIN".equals(users.get(0).getRole()) && !"GESTIONNAIRE".equals(users.get(0).getRole()))) {
            throw new SecurityException("Acces delegation refuse");
        }
        return users.get(0);
    }

    private void recordAudit(String login, Long delegationId, String details) {
        // 0.78: durable audit through AuditTrailService (REQUIRES_NEW);
        // direct persist only as unit-test fallback when not injected.
        if (auditTrail != null) {
            auditTrail.record(login, "DELEGATION", "DELEGATION_PORTEFEUILLE",
                    delegationId, details);
            return;
        }
        JournalAudit audit = new JournalAudit();
        audit.setUtilisateurLogin(login != null && !login.isBlank() ? login : "system");
        audit.setAction("DELEGATION");
        audit.setEntite("DELEGATION_PORTEFEUILLE");
        audit.setEntiteId(delegationId);
        audit.setDetails(details);
        audit.setAdresseIp("internal");
        entityManager.persist(audit);
    }

    private static DelegationDto toDto(DelegationPortefeuille d) {
        return new DelegationDto(
                d.getId(),
                d.getGestionnaireSource().getId(),
                fullName(d.getGestionnaireSource()),
                d.getGestionnaireCible().getId(),
                fullName(d.getGestionnaireCible()),
                d.getDateDebut(),
                d.getDateFin(),
                d.getMotif(),
                Boolean.TRUE.equals(d.getActive())
        );
    }

    private static String fullName(Utilisateur u) {
        String nom = u.getNom() != null ? u.getNom() : "";
        String prenom = u.getPrenom() != null ? u.getPrenom() : "";
        String joined = (prenom + " " + nom).trim();
        return joined.isEmpty() ? u.getLogin() : joined;
    }
}
