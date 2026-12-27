package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.audit.Audited;
import com.immogest.core.dto.AssignmentDto;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidature;
import com.immogest.core.jms.BusinessEventPublisher;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.PersistenceContext;
import jakarta.json.Json;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** F-09 initial assignment, serialized by the property row for RM-07. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class PropertyAssignmentService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private BusinessEventPublisher publisher;

    public PropertyAssignmentService() {
    }

    PropertyAssignmentService(EntityManager entityManager, ManagerAccess managerAccess) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
    }

    @Audited(entity = "CANDIDATURE", action = "MODIFICATION")
    public AssignmentDto assign(long bienId, long candidatureId, int expectedVersion) {
        if (bienId <= 0 || candidatureId <= 0 || expectedVersion < 0) {
            throw new IllegalArgumentException("Invalid property, application or version");
        }
        Bien bien = entityManager.find(Bien.class, bienId, LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        managerAccess.requireDirectPortfolio(bien);
        if (!Objects.equals(bien.getVersion(), expectedVersion)) {
            throw new OptimisticLockException("Property changed since it was loaded");
        }
        if (!"DISPONIBLE".equals(bien.getStatut())) {
            throw new IllegalStateException("Property has already been reserved or rented");
        }

        Candidature selected = entityManager.find(Candidature.class, candidatureId);
        if (selected == null || !Objects.equals(selected.getBien().getId(), bienId)) {
            throw new EntityNotFoundException("Application not found for property");
        }
        if (!List.of("SOUMISE", "FORCEE", "LISTE_ATTENTE").contains(selected.getStatut())) {
            throw new IllegalStateException("Application is not eligible for assignment");
        }
        if (Boolean.TRUE.equals(selected.getCandidat().getBloqueImpayes())) {
            throw new IllegalStateException("Candidate is blocked for unpaid rent");
        }
        if (!hasOverride(selected) && SolvencyPolicy.blocked(
                bien.getLoyerBase(), selected.getRevenusFoyer(), Boolean.TRUE.equals(selected.getAGarant()))) {
            throw new IllegalStateException("Application no longer meets the solvency rule");
        }

        List<Candidature> others = new ArrayList<>(entityManager.createQuery("""
                        SELECT c FROM Candidature c
                        WHERE c.bien.id = :bienId AND c.id <> :selectedId
                          AND c.statut IN ('SOUMISE', 'FORCEE', 'LISTE_ATTENTE')
                        """, Candidature.class)
                .setParameter("bienId", bienId)
                .setParameter("selectedId", candidatureId)
                .getResultList());
        others.sort(Comparator.comparing(Candidature::getRangAttente,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Candidature::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Candidature::getId));

        LocalDateTime now = LocalDateTime.now();
        selected.setStatut("RETENUE");
        selected.setRangAttente(null);
        selected.setDateProposition(now);
        selected.setDateLimiteSignature(now.plusHours(72));
        bien.setStatut("RESERVE");
        int rank = 1;
        for (Candidature other : others) {
            other.setStatut("LISTE_ATTENTE");
            other.setRangAttente(rank++);
        }
        entityManager.flush();
        if (publisher != null) {
            String eventId = UUID.nameUUIDFromBytes(("OffreAttribuee:" + candidatureId)
                    .getBytes(StandardCharsets.UTF_8)).toString();
            publisher.publish("OffreAttribuee", eventId, candidatureId, Json.createObjectBuilder()
                    .add("candidatureId", candidatureId)
                    .add("bienId", bienId)
                    .add("candidatId", selected.getCandidat().getId())
                    .add("dateLimiteSignature", selected.getDateLimiteSignature().toString())
                    .build());
        }
        return new AssignmentDto(bienId, candidatureId, selected.getCandidat().getId(),
                selected.getDateLimiteSignature(), others.size());
    }

    private boolean hasOverride(Candidature application) {
        return application.getJustificationForcage() != null
                && !application.getJustificationForcage().isBlank();
    }
}
