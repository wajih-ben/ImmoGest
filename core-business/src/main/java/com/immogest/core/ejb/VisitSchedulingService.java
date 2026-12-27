package com.immogest.core.ejb;

import com.immogest.core.dto.VisitCreateRequest;
import com.immogest.core.dto.VisitDto;
import com.immogest.core.dto.VisitSlotDto;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.entity.Visite;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** F-06/F-08 visit scheduling and the visit limit from RM-06. */
@Stateless
@RolesAllowed("AGENT_VISITE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class VisitSchedulingService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private SessionContext sessionContext;

    @jakarta.ejb.EJB
    private VisitReminderService reminders;

    public VisitSchedulingService() {
    }

    VisitSchedulingService(EntityManager entityManager, SessionContext sessionContext) {
        this.entityManager = entityManager;
        this.sessionContext = sessionContext;
    }

    public VisitDto schedule(VisitCreateRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.bienId() == null || request.candidatId() == null
                || request.dateDebut() == null || request.dateFin() == null
                || request.bienId() <= 0 || request.candidatId() <= 0
                || !request.dateFin().isAfter(request.dateDebut())
                || !request.dateDebut().toLocalDate().equals(request.dateFin().toLocalDate())) {
            throw new IllegalArgumentException("Visit requires a property, candidate and same-day time range");
        }

        // Every scheduler takes the locks in this order. Agent lock serializes its daily count;
        // property lock serializes bookings made by different agents for the same property.
        Utilisateur agent = currentAgent();
        entityManager.lock(agent, LockModeType.PESSIMISTIC_WRITE);
        Bien bien = entityManager.find(Bien.class, request.bienId(), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        if (!"DISPONIBLE".equals(bien.getStatut())) {
            throw new IllegalStateException("Property is not available for visits");
        }
        Candidat candidate = entityManager.find(Candidat.class, request.candidatId());
        if (candidate == null) {
            throw new EntityNotFoundException("Candidate not found");
        }

        assertSlotAvailable(agent, bien, request.dateDebut(), request.dateFin(), null);

        Visite visit = new Visite();
        visit.setBien(bien);
        visit.setAgent(agent);
        visit.setCandidat(candidate);
        visit.setDateDebut(request.dateDebut());
        visit.setDateFin(request.dateFin());
        visit.setStatut("PLANIFIEE");
        entityManager.persist(visit);
        entityManager.flush();
        remindIfTomorrow(visit);
        return new VisitDto(visit.getId(), bien.getId(), agent.getId(), candidate.getId(),
                visit.getDateDebut(), visit.getDateFin(), visit.getStatut());
    }

    private void assertSlotAvailable(Utilisateur agent, Bien bien, LocalDateTime start, LocalDateTime end,
                                     Long excludedVisitId) {
        var overlapsQuery = entityManager.createQuery("""
                SELECT COUNT(v) FROM Visite v
                WHERE v.statut IN ('PLANIFIEE', 'CONFIRMEE')
                  AND (v.agent.id = :agentId OR v.bien.id = :bienId)
                  AND v.dateDebut < :end AND v.dateFin > :start
                """ + (excludedVisitId == null ? "" : " AND v.id <> :excludedVisitId"), Long.class)
                .setParameter("agentId", agent.getId())
                .setParameter("bienId", bien.getId())
                .setParameter("start", start)
                .setParameter("end", end);
        if (excludedVisitId != null) {
            overlapsQuery.setParameter("excludedVisitId", excludedVisitId);
        }
        if (overlapsQuery.getSingleResult() > 0) {
            throw new IllegalStateException("Agent or property already has a visit at this time");
        }

        LocalDateTime dayStart = start.toLocalDate().atStartOfDay();
        var dailyQuery = entityManager.createQuery("""
                SELECT COUNT(v) FROM Visite v
                WHERE v.agent.id = :agentId AND v.statut IN ('PLANIFIEE', 'CONFIRMEE', 'TERMINEE')
                  AND v.dateDebut >= :dayStart AND v.dateDebut < :nextDay
                """ + (excludedVisitId == null ? "" : " AND v.id <> :excludedVisitId"), Long.class)
                .setParameter("agentId", agent.getId())
                .setParameter("dayStart", dayStart)
                .setParameter("nextDay", dayStart.plusDays(1));
        if (excludedVisitId != null) {
            dailyQuery.setParameter("excludedVisitId", excludedVisitId);
        }
        if (dailyQuery.getSingleResult() >= 10) {
            throw new IllegalStateException("Agent already has 10 visits on this day");
        }
    }

    public List<VisitDto> dailySchedule(LocalDate day) {
        Objects.requireNonNull(day, "day");
        Utilisateur agent = currentAgent();
        LocalDateTime start = day.atStartOfDay();
        return entityManager.createQuery("""
                        SELECT v FROM Visite v
                        WHERE v.agent.id = :agentId AND v.dateDebut >= :start AND v.dateDebut < :end
                        ORDER BY v.dateDebut, v.id
                        """, Visite.class)
                .setParameter("agentId", agent.getId())
                .setParameter("start", start)
                .setParameter("end", start.plusDays(1))
                .getResultList().stream()
                .map(v -> new VisitDto(v.getId(), v.getBien().getId(), agent.getId(),
                        v.getCandidat().getId(), v.getDateDebut(), v.getDateFin(), v.getStatut()))
                .toList();
    }

    public List<VisitSlotDto> propertySchedule(long bienId, LocalDate day) {
        if (bienId <= 0 || day == null) {
            throw new IllegalArgumentException("Invalid property or day");
        }
        currentAgent();
        Bien bien = entityManager.find(Bien.class, bienId);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        LocalDateTime start = day.atStartOfDay();
        return entityManager.createQuery("""
                        SELECT v FROM Visite v
                        WHERE v.bien.id = :bienId AND v.dateDebut >= :start AND v.dateDebut < :end
                          AND v.statut IN ('PLANIFIEE', 'CONFIRMEE')
                        ORDER BY v.dateDebut, v.id
                        """, Visite.class)
                .setParameter("bienId", bienId)
                .setParameter("start", start)
                .setParameter("end", start.plusDays(1))
                .getResultList().stream()
                .map(v -> new VisitSlotDto(v.getId(), v.getAgent().getId(),
                        v.getDateDebut(), v.getDateFin(), v.getStatut()))
                .toList();
    }

    public void cancel(long visitId) {
        Visite visit = ownedVisitForUpdate(visitId);
        if (!List.of("PLANIFIEE", "CONFIRMEE").contains(visit.getStatut())) {
            throw new IllegalStateException("Visit cannot be cancelled in its current status");
        }
        visit.setStatut("ANNULEE");
        entityManager.flush();
    }

    public VisitDto reschedule(long visitId, LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !end.isAfter(start)
                || !start.toLocalDate().equals(end.toLocalDate())) {
            throw new IllegalArgumentException("Visit requires a same-day time range");
        }
        Visite visit = ownedVisitForUpdate(visitId);
        if (!List.of("PLANIFIEE", "CONFIRMEE").contains(visit.getStatut())) {
            throw new IllegalStateException("Visit cannot be rescheduled in its current status");
        }
        Bien bien = visit.getBien();
        if (!"DISPONIBLE".equals(bien.getStatut())) {
            throw new IllegalStateException("Property is not available for visits");
        }
        assertSlotAvailable(visit.getAgent(), bien, start, end, visit.getId());
        visit.setDateDebut(start);
        visit.setDateFin(end);
        visit.setRappelEnvoye(false);
        entityManager.flush();
        remindIfTomorrow(visit.getId(), start.toLocalDate());
        return new VisitDto(visit.getId(), bien.getId(), visit.getAgent().getId(),
                visit.getCandidat().getId(), start, end, visit.getStatut());
    }

    public void complete(long visitId, String report) {
        if (report == null || report.isBlank() || report.length() > 5000) {
            throw new IllegalArgumentException("Visit report must contain 1 to 5000 characters");
        }
        Visite visit = ownedVisitForUpdate(visitId);
        if (!List.of("PLANIFIEE", "CONFIRMEE").contains(visit.getStatut())) {
            throw new IllegalStateException("Visit cannot be completed in its current status");
        }
        visit.setCompteRendu(report.trim());
        visit.setStatut("TERMINEE");
        entityManager.flush();
    }

    private Visite ownedVisitForUpdate(long visitId) {
        if (visitId <= 0) {
            throw new IllegalArgumentException("Invalid visit ID");
        }
        Utilisateur agent = currentAgent();
        entityManager.lock(agent, LockModeType.PESSIMISTIC_WRITE);
        List<Long> propertyIds = entityManager.createQuery("""
                        SELECT v.bien.id FROM Visite v
                        WHERE v.id = :visitId AND v.agent.id = :agentId
                        """, Long.class)
                .setParameter("visitId", visitId)
                .setParameter("agentId", agent.getId())
                .getResultList();
        if (propertyIds.isEmpty()) {
            throw new EntityNotFoundException("Visit not found for agent");
        }
        Bien bien = entityManager.find(Bien.class, propertyIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        Visite visit = entityManager.find(Visite.class, visitId);
        if (visit == null || !Objects.equals(visit.getAgent().getId(), agent.getId())) {
            throw new EntityNotFoundException("Visit not found for agent");
        }
        return visit;
    }

    private void remindIfTomorrow(Visite visit) {
        if (visit != null && visit.getDateDebut() != null) {
            remindIfTomorrow(visit.getId(), visit.getDateDebut().toLocalDate());
        }
    }

    private void remindIfTomorrow(Long visitId, LocalDate visitDate) {
        if (visitId != null && visitDate != null && visitDate.equals(LocalDate.now().plusDays(1))) {
            reminders.remind(visitId, visitDate);
        }
    }

    private Utilisateur currentAgent() {
        String principal = sessionContext.getCallerPrincipal().getName();
        if (principal == null || principal.isBlank()) {
            throw new SecurityException("Caller identity is missing");
        }
        List<Utilisateur> users = entityManager.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.keycloakId = :principal", Utilisateur.class)
                .setParameter("principal", principal).setMaxResults(1).getResultList();
        if (users.isEmpty()) {
            users = entityManager.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.login = :principal", Utilisateur.class)
                    .setParameter("principal", principal).setMaxResults(1).getResultList();
        }
        if (users.isEmpty() || !Boolean.TRUE.equals(users.get(0).getActif())
                || !"AGENT_VISITE".equals(users.get(0).getRole())) {
            throw new SecurityException("No active visit agent profile for caller");
        }
        return users.get(0);
    }
}
