package com.immogest.core.ejb;

import jakarta.ejb.EJB;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDate;
import java.util.List;

/** Hourly J-1 scan; unsent reminders are picked up again after a restart. */
@Singleton
@Startup
public class VisitReminderTimer {
    private static final System.Logger LOG = System.getLogger(VisitReminderTimer.class.getName());

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private VisitReminderService reminders;

    @Schedule(hour = "*", minute = "0", second = "0", persistent = false)
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void scan() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        List<Long> ids = entityManager.createQuery("""
                        SELECT v.id FROM Visite v
                        WHERE v.dateDebut >= :start AND v.dateDebut < :end
                          AND v.statut IN ('PLANIFIEE', 'CONFIRMEE') AND v.rappelEnvoye = false
                        ORDER BY v.dateDebut, v.id
                        """, Long.class)
                .setParameter("start", tomorrow.atStartOfDay())
                .setParameter("end", tomorrow.plusDays(1).atStartOfDay())
                .getResultList();
        for (Long id : ids) {
            try {
                reminders.remind(id, tomorrow);
            } catch (RuntimeException failure) {
                LOG.log(System.Logger.Level.ERROR, "Could not publish visit reminder " + id, failure);
            }
        }
    }
}
