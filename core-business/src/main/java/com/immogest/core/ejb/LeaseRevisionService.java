package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.RentRevisionDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.jms.BusinessEventPublisher;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;
import jakarta.json.Json;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** RM-06: one rent revision per rolling year, capped by the agreed percentage. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class LeaseRevisionService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @EJB
    private BusinessEventPublisher publisher;

    private Clock clock = Clock.systemDefaultZone();

    public LeaseRevisionService() {
    }

    LeaseRevisionService(EntityManager entityManager, ManagerAccess managerAccess, Clock clock) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
        this.clock = clock;
    }

    public RentRevisionDto revise(long leaseId, int expectedVersion,
                                  LocalDate revisionDate, BigDecimal newRent) {
        if (leaseId <= 0 || expectedVersion < 0 || revisionDate == null
                || invalidRent(newRent)) {
            throw new IllegalArgumentException("Invalid lease revision details");
        }
        Bail lease = entityManager.find(Bail.class, leaseId, LockModeType.PESSIMISTIC_WRITE);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        entityManager.refresh(lease, LockModeType.PESSIMISTIC_WRITE);
        managerAccess.requireDirectPortfolio(lease.getBien());
        if (!Objects.equals(lease.getVersion(), expectedVersion)) {
            throw new OptimisticLockException("Lease changed since it was loaded");
        }
        if (!"ACTIF".equals(lease.getStatut())) {
            throw new IllegalStateException("Only active leases can be revised");
        }
        if (revisionDate.isAfter(LocalDate.now(clock))
                || revisionDate.isBefore(lease.getDateDebut().plusYears(1))
                || revisionDate.isAfter(lease.getDateFin())
                || lease.getDerniereRevision() != null
                && revisionDate.isBefore(lease.getDerniereRevision().plusYears(1))) {
            throw new IllegalStateException("Rent may be revised only once per rolling year of the lease");
        }
        BigDecimal percentage = lease.getIndiceRevision();
        if (percentage == null || percentage.signum() < 0
                || percentage.compareTo(new BigDecimal("100")) > 0
                || percentage.scale() > 3) {
            throw new IllegalStateException("Lease has no valid agreed revision index");
        }
        BigDecimal previous = lease.getLoyerMensuel();
        BigDecimal maximum = previous.multiply(BigDecimal.ONE.add(
                percentage.movePointLeft(2))).setScale(2, RoundingMode.DOWN);
        if (newRent.compareTo(maximum) > 0) {
            throw new IllegalStateException("New rent exceeds the agreed revision index");
        }
        lease.setLoyerMensuel(newRent);
        lease.setDerniereRevision(revisionDate);
        entityManager.flush();
        if (publisher != null) {
            String eventId = UUID.nameUUIDFromBytes(("LoyerRevise:" + leaseId + ":" + revisionDate)
                    .getBytes(StandardCharsets.UTF_8)).toString();
            publisher.publish("LoyerRevise", eventId, leaseId, Json.createObjectBuilder()
                    .add("bailId", leaseId)
                    .add("nouveauLoyer", newRent)
                    .add("dateEffet", revisionDate.toString())
                    .build());
        }
        return new RentRevisionDto(leaseId, previous, newRent, percentage,
                revisionDate, lease.getVersion());
    }

    private boolean invalidRent(BigDecimal value) {
        return value == null || value.signum() <= 0 || value.scale() > 2
                || value.precision() - value.scale() > 10;
    }
}
