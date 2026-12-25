package com.immogest.core.ejb;

import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.entity.Visite;
import com.immogest.core.jms.BusinessEventPublisher;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.json.Json;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** F-10: publishes one J-1 reminder for a visit in its current time slot. */
@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class VisitReminderService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private BusinessEventPublisher publisher;

    public boolean remind(long visitId, LocalDate visitDay) {
        if (visitId <= 0 || visitDay == null) {
            throw new IllegalArgumentException("Invalid visit or day");
        }
        if (!visitDay.equals(LocalDate.now().plusDays(1))) {
            return false;
        }
        List<Object[]> ownerIds = entityManager.createQuery("""
                        SELECT v.agent.id, v.bien.id FROM Visite v WHERE v.id = :id
                        """, Object[].class)
                .setParameter("id", visitId).getResultList();
        if (ownerIds.isEmpty()) {
            return false;
        }
        // Match the visit scheduling lock order: agent, property, then visit.
        Utilisateur agent = entityManager.find(Utilisateur.class, ownerIds.get(0)[0], LockModeType.PESSIMISTIC_WRITE);
        Bien bien = entityManager.find(Bien.class, ownerIds.get(0)[1], LockModeType.PESSIMISTIC_WRITE);
        if (agent == null || bien == null) {
            return false;
        }
        Visite visit = entityManager.find(Visite.class, visitId, LockModeType.PESSIMISTIC_WRITE);
        if (visit == null || !List.of("PLANIFIEE", "CONFIRMEE").contains(visit.getStatut())
                || Boolean.TRUE.equals(visit.getRappelEnvoye())
                || !visitDay.equals(visit.getDateDebut().toLocalDate())) {
            return false;
        }
        String eventId = UUID.randomUUID().toString();
        publisher.publish("VisiteRappelJ1", eventId, visitId, Json.createObjectBuilder()
                .add("visiteId", visitId)
                .add("bienId", bien.getId())
                .add("candidatId", visit.getCandidat().getId())
                .add("agentId", agent.getId())
                .add("dateDebut", visit.getDateDebut().toString())
                .add("emailCandidat", visit.getCandidat().getEmail())
                .build());
        visit.setRappelEnvoye(true);
        entityManager.flush();
        return true;
    }
}
