package com.immogest.core.ejb;

import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Candidature;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** RM-01: expires a single offer and promotes the next eligible candidate. */
@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
public class OfferExpirationService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public OfferExpirationService() {
    }

    OfferExpirationService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public boolean expire(long candidatureId, LocalDateTime now) {
        if (candidatureId <= 0 || now == null) {
            throw new IllegalArgumentException("Invalid offer or time");
        }
        List<Long> propertyIds = entityManager.createQuery(
                        "SELECT c.bien.id FROM Candidature c WHERE c.id = :id", Long.class)
                .setParameter("id", candidatureId).getResultList();
        if (propertyIds.isEmpty()) {
            return false;
        }
        // Same first lock as initial assignment and future bail signing.
        Bien bien = entityManager.find(Bien.class, propertyIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null || !"RESERVE".equals(bien.getStatut())) {
            return false;
        }
        Candidature expired = entityManager.find(Candidature.class, candidatureId);
        if (expired == null || !"RETENUE".equals(expired.getStatut())
                || expired.getDateLimiteSignature() == null
                || expired.getDateLimiteSignature().isAfter(now)) {
            return false;
        }
        expired.setStatut("EXPIREE");
        for (Bail lease : entityManager.createQuery("""
                        SELECT b FROM Bail b WHERE b.candidature.id = :id
                          AND b.statut = 'EN_ATTENTE_SIGNATURE'
                        """, Bail.class)
                .setParameter("id", candidatureId).getResultList()) {
            lease.setStatut("RESILIE");
        }

        List<Candidature> waiting = new ArrayList<>(entityManager.createQuery("""
                        SELECT c FROM Candidature c
                        WHERE c.bien.id = :bienId AND c.statut = 'LISTE_ATTENTE'
                        """, Candidature.class)
                .setParameter("bienId", bien.getId()).getResultList());
        waiting.sort(Comparator.comparing(Candidature::getRangAttente,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Candidature::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Candidature::getId));

        Candidature next = null;
        for (Candidature candidate : waiting) {
            if (!Boolean.TRUE.equals(candidate.getCandidat().getBloqueImpayes())
                    && (candidate.getJustificationForcage() != null
                    && !candidate.getJustificationForcage().isBlank() || !SolvencyPolicy.blocked(
                    bien.getLoyerBase(), candidate.getRevenusFoyer(),
                    Boolean.TRUE.equals(candidate.getAGarant())))) {
                next = candidate;
                break;
            }
        }
        if (next == null) {
            bien.setStatut("DISPONIBLE");
        } else {
            next.setStatut("RETENUE");
            next.setRangAttente(null);
            next.setDateProposition(now);
            next.setDateLimiteSignature(now.plusHours(48));
            int rank = 1;
            for (Candidature candidate : waiting) {
                if (candidate != next) {
                    candidate.setRangAttente(rank++);
                }
            }
        }
        entityManager.flush();
        return true;
    }
}
