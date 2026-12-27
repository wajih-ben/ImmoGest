package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.jms.BusinessEventPublisher;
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
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Ends an active lease and makes its property available again. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class LeaseTerminationService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private BusinessEventPublisher publisher;

    public LeaseDto terminate(long leaseId, int expectedVersion, LocalDate effectiveDate) {
        if (leaseId <= 0 || expectedVersion < 0 || effectiveDate == null) {
            throw new IllegalArgumentException("Invalid lease termination request");
        }
        List<Long> propertyIds = entityManager.createQuery(
                        "SELECT b.bien.id FROM Bail b WHERE b.id = :id", Long.class)
                .setParameter("id", leaseId).getResultList();
        if (propertyIds.isEmpty()) {
            throw new EntityNotFoundException("Lease not found");
        }
        Bien bien = entityManager.find(Bien.class, propertyIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        managerAccess.requireDirectPortfolio(bien);
        Bail lease = entityManager.find(Bail.class, leaseId, LockModeType.PESSIMISTIC_WRITE);
        if (lease == null || !Objects.equals(lease.getBien().getId(), bien.getId())) {
            throw new EntityNotFoundException("Lease not found for property");
        }
        if (!Objects.equals(lease.getVersion(), expectedVersion)) {
            throw new OptimisticLockException("Lease changed since it was loaded");
        }
        if (!"ACTIF".equals(lease.getStatut()) || !"LOUE".equals(bien.getStatut())) {
            throw new IllegalStateException("Lease and property must be active to terminate");
        }
        if (effectiveDate.isBefore(lease.getDateDebut())
                || effectiveDate.isAfter(lease.getDateFin())
                || effectiveDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Termination date must fall within the elapsed lease term");
        }
        lease.setDateFin(effectiveDate);
        lease.setStatut("RESILIE");
        bien.setStatut("DISPONIBLE");
        entityManager.flush();

        String eventId = UUID.nameUUIDFromBytes(("BailTermine:" + leaseId)
                .getBytes(StandardCharsets.UTF_8)).toString();
        publisher.publish("BailTermine", eventId, leaseId, Json.createObjectBuilder()
                .add("bailId", leaseId)
                .add("bienId", bien.getId())
                .add("locataireId", lease.getLocataire().getId())
                .add("dateFin", effectiveDate.toString())
                .build());
        return new LeaseDto(leaseId, lease.getReference(), bien.getId(),
                lease.getCandidature() == null ? null : lease.getCandidature().getId(),
                lease.getLocataire().getId(), lease.getDateDebut(), lease.getDateFin(),
                lease.getLoyerMensuel(), lease.getChargesMensuelles(), lease.getDepotGarantie(),
                lease.getIndiceRevision(), lease.getStatut());
    }
}
