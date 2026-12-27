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
import java.util.List;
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
        // 0.79: counts cover the own portfolio plus actively delegated ones.
        List<Long> managerIds = managerAccess.accessibleManagerIds();
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        return new DashboardIndicatorsDto(
                propertyCount(managerIds, "DISPONIBLE"),
                propertyCount(managerIds, "RESERVE"),
                propertyCount(managerIds, "LOUE"),
                count("""
                        SELECT COUNT(v) FROM Visite v
                        WHERE v.bien.gestionnaire.id IN :managerIds
                          AND v.dateDebut >= :start AND v.dateDebut < :end
                          AND v.statut IN ('PLANIFIEE', 'CONFIRMEE')
                        """, managerIds, dayStart, dayEnd),
                count("""
                        SELECT COUNT(c) FROM Candidature c
                        WHERE c.bien.gestionnaire.id IN :managerIds
                          AND c.statut IN ('SOUMISE', 'FORCEE')
                        """, managerIds),
                count("""
                        SELECT COUNT(b) FROM Bail b
                        WHERE b.bien.gestionnaire.id IN :managerIds AND b.statut = 'ACTIF'
                        """, managerIds),
                LocalDateTime.now());
    }

    private long propertyCount(List<Long> managerIds, String status) {
        return entityManager.createQuery("""
                        SELECT COUNT(b) FROM Bien b
                        WHERE b.gestionnaire.id IN :managerIds AND b.statut = :status
                        """, Long.class)
                .setParameter("managerIds", managerIds)
                .setParameter("status", status)
                .getSingleResult();
    }

    private long count(String query, List<Long> managerIds) {
        return entityManager.createQuery(query, Long.class)
                .setParameter("managerIds", managerIds).getSingleResult();
    }

    private long count(String query, List<Long> managerIds, LocalDateTime start, LocalDateTime end) {
        return entityManager.createQuery(query, Long.class)
                .setParameter("managerIds", managerIds)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();
    }
}
