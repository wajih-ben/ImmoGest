package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.RoleFieldFilter;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidature;
import com.immogest.core.jms.BusinessEventPublisher;
import com.immogest.core.validation.OverrideReason;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.json.Json;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** RM-02: a manager may force a solvency-blocked application with a reason. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class ApplicationOverrideService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private BusinessEventPublisher publisher;

    public ApplicationDto force(long candidatureId, @OverrideReason String justification) {
        if (candidatureId <= 0 || justification == null || justification.isBlank()
                || justification.trim().length() > 2000) {
            throw new IllegalArgumentException("A justification of 1 to 2000 characters is required");
        }
        List<Long> propertyIds = entityManager.createQuery(
                        "SELECT c.bien.id FROM Candidature c WHERE c.id = :id", Long.class)
                .setParameter("id", candidatureId).getResultList();
        if (propertyIds.isEmpty()) {
            throw new EntityNotFoundException("Application not found");
        }
        Bien bien = entityManager.find(Bien.class, propertyIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        managerAccess.requireDirectPortfolio(bien);
        Candidature application = entityManager.find(Candidature.class, candidatureId, LockModeType.PESSIMISTIC_WRITE);
        if (application == null || !bien.getId().equals(application.getBien().getId())) {
            throw new EntityNotFoundException("Application not found for property");
        }
        if (!"DISPONIBLE".equals(bien.getStatut())
                || !"BLOQUEE_SOLVABILITE".equals(application.getStatut())) {
            throw new IllegalStateException("Only a blocked application for an available property can be forced");
        }
        if (Boolean.TRUE.equals(application.getCandidat().getBloqueImpayes())) {
            throw new IllegalStateException("Candidate is blocked for unpaid rent");
        }
        if (!SolvencyPolicy.blocked(bien.getLoyerBase(), application.getRevenusFoyer(),
                Boolean.TRUE.equals(application.getAGarant()))) {
            throw new IllegalStateException("Application no longer requires a solvency override");
        }
        String reason = justification.trim();
        application.setJustificationForcage(reason);
        application.setStatut("FORCEE");
        entityManager.flush();

        long managerId = managerAccess.current().getId();
        long ownerId = bien.getProprietaire().getId();
        String eventId = UUID.nameUUIDFromBytes(("CandidatureForcee:" + candidatureId)
                .getBytes(StandardCharsets.UTF_8)).toString();
        publisher.publish("CandidatureForcee", eventId, candidatureId, Json.createObjectBuilder()
                .add("candidatureId", candidatureId)
                .add("bienId", bien.getId())
                .add("proprietaireId", ownerId)
                .add("gestionnaireId", managerId)
                .add("justification", reason)
                .build());
        // S-08 : vue gestionnaire, revenus visibles pour l'instruction du dossier.
        return RoleFieldFilter.applicationForRole(new ApplicationDto(application.getId(), bien.getId(), application.getCandidat().getId(),
                application.getRevenusFoyer(), Boolean.TRUE.equals(application.getAGarant()), application.getStatut()), "GESTIONNAIRE");
    }
}
