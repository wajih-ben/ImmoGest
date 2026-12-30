package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.RoleFieldFilter;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Candidature;
import com.immogest.core.entity.Utilisateur;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.Remove;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateful;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** F-07 staged, persisted candidature for the authenticated candidate. */
@Stateful
@RolesAllowed("LOCATAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class ApplicationDraftService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    private Long draftId;

    public ApplicationDraftService() {
    }

    ApplicationDraftService(EntityManager entityManager, SessionContext sessionContext) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
    }

    public ApplicationDto start(long bienId, BigDecimal householdIncome) {
        if (draftId != null) {
            throw new IllegalStateException("A draft is already active in this session");
        }
        if (bienId <= 0 || householdIncome == null || householdIncome.signum() <= 0
                || householdIncome.scale() > 2 || householdIncome.precision() - householdIncome.scale() > 10) {
            throw new IllegalArgumentException("Invalid property or household income");
        }
        Candidat candidate = currentCandidate();
        entityManager.lock(candidate, LockModeType.PESSIMISTIC_WRITE);
        if (Boolean.TRUE.equals(candidate.getBloqueImpayes())) {
            throw new IllegalStateException("Candidate is blocked for unpaid rent");
        }
        Bien bien = entityManager.find(Bien.class, bienId);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        if (!"DISPONIBLE".equals(bien.getStatut())) {
            throw new IllegalStateException("Property is not available");
        }
        Long existing = entityManager.createQuery("""
                        SELECT COUNT(c) FROM Candidature c
                        WHERE c.bien.id = :bienId AND c.candidat.id = :candidateId
                          AND c.statut NOT IN ('REFUSEE', 'EXPIREE')
                        """, Long.class)
                .setParameter("bienId", bienId)
                .setParameter("candidateId", candidate.getId())
                .getSingleResult();
        if (existing > 0) {
            List<Candidature> drafts = entityManager.createQuery("""
                            SELECT c FROM Candidature c
                            WHERE c.bien.id = :bienId AND c.candidat.id = :candidateId
                              AND c.statut = 'BROUILLON'
                            ORDER BY c.id DESC
                            """, Candidature.class)
                    .setParameter("bienId", bienId)
                    .setParameter("candidateId", candidate.getId())
                    .setMaxResults(1).getResultList();
            if (!drafts.isEmpty()) {
                Candidature resumed = drafts.get(0);
                resumed.setRevenusFoyer(householdIncome);
                draftId = resumed.getId();
                entityManager.flush();
                return dto(resumed);
            }
            throw new IllegalStateException("Candidate already has an active application for this property");
        }
        Candidature application = new Candidature();
        application.setBien(bien);
        application.setCandidat(candidate);
        application.setRevenusFoyer(householdIncome);
        application.setStatut("BROUILLON");
        entityManager.persist(application);
        entityManager.flush();
        draftId = application.getId();
        return dto(application);
    }

    public ApplicationDto setGuarantor(boolean hasGuarantor, String name, BigDecimal income) {
        Candidature application = draft();
        if (hasGuarantor && (name == null || name.isBlank() || name.trim().length() > 150
                || income == null || income.signum() <= 0 || income.scale() > 2
                || income.precision() - income.scale() > 10)) {
            throw new IllegalArgumentException("Guarantor name and positive income are required");
        }
        if (!hasGuarantor && (name != null && !name.isBlank() || income != null)) {
            throw new IllegalArgumentException("Guarantor details require a guarantor");
        }
        application.setAGarant(hasGuarantor);
        application.setNomGarant(hasGuarantor ? name.trim() : null);
        application.setRevenusGarant(hasGuarantor ? income : null);
        entityManager.flush();
        return dto(application);
    }

    public ApplicationDto submit() {
        Candidature application = draft();
        if (Boolean.TRUE.equals(application.getCandidat().getBloqueImpayes())) {
            throw new IllegalStateException("Candidate is blocked for unpaid rent");
        }
        boolean blocked = SolvencyPolicy.blocked(application.getBien().getLoyerBase(),
                application.getRevenusFoyer(), Boolean.TRUE.equals(application.getAGarant()));
        application.setStatut(blocked ? "BLOQUEE_SOLVABILITE" : "SOUMISE");
        entityManager.flush();
        draftId = null;
        return dto(application);
    }

    @Remove
    public void close() {
        draftId = null;
    }

    private Candidature draft() {
        if (draftId == null) {
            throw new IllegalStateException("No active draft in this session");
        }
        Candidature application = entityManager.find(Candidature.class, draftId);
        if (application == null || !"BROUILLON".equals(application.getStatut())) {
            throw new IllegalStateException("Draft is no longer editable");
        }
        if (!Objects.equals(application.getCandidat().getId(), currentCandidate().getId())) {
            throw new SecurityException("Draft belongs to another candidate");
        }
        return application;
    }

    private Candidat currentCandidate() {
        String principal = sessionContext.getCallerPrincipal().getName();
        if (principal == null || principal.isBlank()) {
            throw new SecurityException("Caller identity is missing");
        }
        List<Candidat> candidates = entityManager.createQuery("""
                        SELECT c FROM Candidat c JOIN c.utilisateur u
                        WHERE (u.clerkId = :principal OR u.login = :principal)
                          AND u.actif = true AND u.role = 'LOCATAIRE'
                        """, Candidat.class)
                .setParameter("principal", principal).setMaxResults(1).getResultList();
        if (!candidates.isEmpty()) return candidates.get(0);

        List<Utilisateur> accounts = entityManager.createQuery("""
                        SELECT u FROM Utilisateur u
                        WHERE (u.clerkId = :principal OR u.login = :principal)
                          AND u.actif = true AND u.role = 'LOCATAIRE'
                        """, Utilisateur.class)
                .setParameter("principal", principal).setMaxResults(1).getResultList();
        if (accounts.isEmpty()) throw new SecurityException("No active tenant account for caller");

        Utilisateur account = accounts.get(0);
        entityManager.lock(account, LockModeType.PESSIMISTIC_WRITE);
        // The account lock serializes simultaneous first applications in separate tabs.
        candidates = entityManager.createQuery("SELECT c FROM Candidat c WHERE c.utilisateur.id = :accountId", Candidat.class)
                .setParameter("accountId", account.getId()).setMaxResults(1).getResultList();
        if (!candidates.isEmpty()) return candidates.get(0);

        Candidat candidate = new Candidat();
        candidate.setUtilisateur(account);
        candidate.setNom(account.getNom());
        candidate.setPrenom(account.getPrenom());
        candidate.setEmail(account.getEmail());
        candidate.setTelephone(account.getTelephone());
        entityManager.persist(candidate);
        entityManager.flush();
        return candidate;
    }

    private ApplicationDto dto(Candidature application) {
        // S-08 : vue du candidat (LOCATAIRE), revenus visibles par lui seul ici.
        return RoleFieldFilter.applicationForRole(new ApplicationDto(application.getId(), application.getBien().getId(),
                application.getCandidat().getId(), application.getRevenusFoyer(),
                Boolean.TRUE.equals(application.getAGarant()), application.getStatut()), "LOCATAIRE");
    }
}
