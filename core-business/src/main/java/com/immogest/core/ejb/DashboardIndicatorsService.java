package com.immogest.core.ejb;

import com.immogest.core.dto.DashboardIndicatorsDto;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.AsyncResult;
import jakarta.ejb.Asynchronous;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.Future;

/** E1-11: computes E2's manager dashboard counts outside the calling thread. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
public class DashboardIndicatorsService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @Asynchronous
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public Future<DashboardIndicatorsDto> forCurrentManager() {
        return new AsyncResult<>(calculate());
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public DashboardIndicatorsDto snapshot() {
        return calculate();
    }

    private DashboardIndicatorsDto calculate() {
        long managerId = managerAccess.current().getId();
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        return new DashboardIndicatorsDto(
                propertyCount(managerId, "DISPONIBLE"),
                propertyCount(managerId, "RESERVE"),
                propertyCount(managerId, "LOUE"),
                count("""
                        SELECT COUNT(v) FROM Visite v
                        WHERE v.bien.gestionnaire.id = :managerId
                          AND v.dateDebut >= :start AND v.dateDebut < :end
                          AND v.statut IN ('PLANIFIEE', 'CONFIRMEE')
                        """, managerId, dayStart, dayEnd),
                count("""
                        SELECT COUNT(c) FROM Candidature c
                        WHERE c.bien.gestionnaire.id = :managerId
                          AND c.statut IN ('SOUMISE', 'FORCEE')
                        """, managerId),
                count("""
                        SELECT COUNT(b) FROM Bail b
                        WHERE b.bien.gestionnaire.id = :managerId AND b.statut = 'ACTIF'
                        """, managerId),
                LocalDateTime.now());
    }

    private long propertyCount(long managerId, String status) {
        return entityManager.createQuery("""
                        SELECT COUNT(b) FROM Bien b
                        WHERE b.gestionnaire.id = :managerId AND b.statut = :status
                        """, Long.class)
                .setParameter("managerId", managerId)
                .setParameter("status", status)
                .getSingleResult();
    }

    private long count(String query, long managerId) {
        return entityManager.createQuery(query, Long.class)
                .setParameter("managerId", managerId).getSingleResult();
    }

    private long count(String query, long managerId, LocalDateTime start, LocalDateTime end) {
        return entityManager.createQuery(query, Long.class)
                .setParameter("managerId", managerId)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();
    }
}
