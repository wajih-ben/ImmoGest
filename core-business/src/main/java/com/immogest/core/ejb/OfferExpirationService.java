package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Candidature;
import com.immogest.core.jms.BusinessEventPublisher;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** RM-01: expires a single offer and promotes the next eligible candidate. */
@Stateless
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
public class OfferExpirationService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private BusinessEventPublisher publisher;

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
        if (publisher != null) {
            String expiredEventId = UUID.nameUUIDFromBytes(("OffreExpiree:" + candidatureId)
                    .getBytes(StandardCharsets.UTF_8)).toString();
            JsonObjectBuilder expiredPayload = Json.createObjectBuilder()
                    .add("candidatureId", candidatureId)
                    .add("bienId", bien.getId())
                    .add("candidatIdExpirant", expired.getCandidat().getId());
            if (next == null) {
                expiredPayload.addNull("prochainCandidatId");
            } else {
                expiredPayload.add("prochainCandidatId", next.getCandidat().getId());
            }
            publisher.publish("OffreExpiree", expiredEventId, candidatureId, expiredPayload.build());
            if (next != null) {
                String assignedEventId = UUID.nameUUIDFromBytes(("OffreAttribuee:" + next.getId())
                        .getBytes(StandardCharsets.UTF_8)).toString();
                publisher.publish("OffreAttribuee", assignedEventId, next.getId(), Json.createObjectBuilder()
                        .add("candidatureId", next.getId())
                        .add("bienId", bien.getId())
                        .add("candidatId", next.getCandidat().getId())
                        .add("dateLimiteSignature", next.getDateLimiteSignature().toString())
                        .build());
            }
        }
        return true;
    }
}
