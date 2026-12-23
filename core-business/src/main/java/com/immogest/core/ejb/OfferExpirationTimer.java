package com.immogest.core.ejb;

import jakarta.ejb.EJB;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDateTime;
import java.util.List;

/** Scans persisted offer deadlines every five minutes, including after restart. */
@Singleton
@Startup
public class OfferExpirationTimer {
    private static final System.Logger LOG = System.getLogger(OfferExpirationTimer.class.getName());

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private OfferExpirationService expiration;

    @Schedule(hour = "*", minute = "*/5", second = "0", persistent = false)
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        List<Long> ids = entityManager.createQuery("""
                        SELECT c.id FROM Candidature c
                        WHERE c.statut = 'RETENUE' AND c.dateLimiteSignature <= :now
                        ORDER BY c.dateLimiteSignature, c.id
                        """, Long.class)
                .setParameter("now", now)
                .setMaxResults(100)
                .getResultList();
        for (Long id : ids) {
            try {
                expiration.expire(id, now);
            } catch (RuntimeException failure) {
                LOG.log(System.Logger.Level.ERROR, "Could not expire offer " + id, failure);
            }
        }
    }
}
