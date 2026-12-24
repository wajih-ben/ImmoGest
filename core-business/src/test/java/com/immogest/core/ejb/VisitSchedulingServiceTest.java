package com.immogest.core.ejb;

import com.immogest.core.dto.VisitCreateRequest;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Utilisateur;
import com.immogest.core.entity.Visite;
import jakarta.ejb.SessionContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VisitSchedulingServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final SessionContext context = mock(SessionContext.class);
    private final TypedQuery<Utilisateur> userQuery = mock(TypedQuery.class);
    private final TypedQuery<Long> countQuery = mock(TypedQuery.class);
    private final Utilisateur agent = mock(Utilisateur.class);
    private final Bien bien = new Appartement();
    private final Candidat candidate = mock(Candidat.class);
    private final VisitSchedulingService service = new VisitSchedulingService(entityManager, context);
    private final VisitCreateRequest request = new VisitCreateRequest(7L, 8L,
            LocalDateTime.of(2030, 5, 12, 10, 0), LocalDateTime.of(2030, 5, 12, 11, 0));

    @BeforeEach
    void setup() {
        Principal principal = () -> "agent-keycloak-id";
        when(context.getCallerPrincipal()).thenReturn(principal);
        when(entityManager.createQuery(anyString(), eq(Utilisateur.class))).thenReturn(userQuery);
        when(userQuery.setParameter(anyString(), any())).thenReturn(userQuery);
        when(userQuery.setMaxResults(1)).thenReturn(userQuery);
        when(userQuery.getResultList()).thenReturn(List.of(agent));
        when(agent.getId()).thenReturn(3L);
        when(agent.getActif()).thenReturn(true);
        when(agent.getRole()).thenReturn("AGENT_VISITE");
        when(entityManager.find(Bien.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(entityManager.find(Candidat.class, 8L)).thenReturn(candidate);
        when(candidate.getId()).thenReturn(8L);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.setParameter(anyString(), any())).thenReturn(countQuery);
    }

    @Test
    void locksAgentBeforePropertyAndCreatesVisit() {
        when(countQuery.getSingleResult()).thenReturn(0L, 9L);

        service.schedule(request);

        InOrder order = inOrder(entityManager);
        order.verify(entityManager).lock(agent, LockModeType.PESSIMISTIC_WRITE);
        order.verify(entityManager).find(Bien.class, 7L, LockModeType.PESSIMISTIC_WRITE);
        order.verify(entityManager).persist(any(Visite.class));
        verify(entityManager).flush();
    }

    @Test
    void rejectsOverlapBeforeCountingOrWriting() {
        when(countQuery.getSingleResult()).thenReturn(1L);

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> service.schedule(request));

        assertEquals("Agent or property already has a visit at this time", error.getMessage());
        verify(entityManager, never()).persist(any(Visite.class));
    }

    @Test
    void rejectsEleventhVisit() {
        when(countQuery.getSingleResult()).thenReturn(0L, 10L);

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> service.schedule(request));

        assertEquals("Agent already has 10 visits on this day", error.getMessage());
        verify(entityManager, never()).persist(any(Visite.class));
    }

    @Test
    void rejectsCrossDayRangeBeforeLocking() {
        VisitCreateRequest invalid = new VisitCreateRequest(7L, 8L,
                LocalDateTime.of(2030, 5, 12, 23, 0), LocalDateTime.of(2030, 5, 13, 0, 30));

        assertThrows(IllegalArgumentException.class, () -> service.schedule(invalid));

        verify(entityManager, never()).lock(any(), any());
    }

    @Test
    void propertyScheduleShowsSlotsWithoutCandidateDetails() {
        TypedQuery<Visite> visitsQuery = mock(TypedQuery.class);
        Visite visit = mock(Visite.class);
        when(entityManager.find(Bien.class, 7L)).thenReturn(bien);
        when(entityManager.createQuery(anyString(), eq(Visite.class))).thenReturn(visitsQuery);
        when(visitsQuery.setParameter(anyString(), any())).thenReturn(visitsQuery);
        when(visitsQuery.getResultList()).thenReturn(List.of(visit));
        when(visit.getAgent()).thenReturn(agent);
        when(visit.getStatut()).thenReturn("PLANIFIEE");

        assertEquals(3L, service.propertySchedule(7L, request.dateDebut().toLocalDate())
                .get(0).agentId());
    }

    @Test
    void cancellingOwnVisitReleasesItsSlot() {
        Visite visit = mock(Visite.class);
        when(countQuery.getResultList()).thenReturn(List.of(7L));
        when(entityManager.find(Visite.class, 12L)).thenReturn(visit);
        when(visit.getAgent()).thenReturn(agent);
        when(visit.getStatut()).thenReturn("PLANIFIEE");

        service.cancel(12L);

        verify(visit).setStatut("ANNULEE");
        verify(entityManager).flush();
    }

    @Test
    void cannotCancelAnotherAgentsVisit() {
        when(countQuery.getResultList()).thenReturn(List.of());

        assertThrows(jakarta.persistence.EntityNotFoundException.class, () -> service.cancel(12L));

        verify(entityManager, never()).find(Visite.class, 12L);
    }

    @Test
    void completionStoresReportAndKeepsVisitInDailyLimit() {
        Visite visit = mock(Visite.class);
        when(countQuery.getResultList()).thenReturn(List.of(7L));
        when(entityManager.find(Visite.class, 12L)).thenReturn(visit);
        when(visit.getAgent()).thenReturn(agent);
        when(visit.getStatut()).thenReturn("CONFIRMEE");

        service.complete(12L, "  Visited apartment  ");

        verify(visit).setCompteRendu("Visited apartment");
        verify(visit).setStatut("TERMINEE");
        verify(entityManager).flush();
    }

    @Test
    void cannotCompleteCancelledVisit() {
        Visite visit = mock(Visite.class);
        when(countQuery.getResultList()).thenReturn(List.of(7L));
        when(entityManager.find(Visite.class, 12L)).thenReturn(visit);
        when(visit.getAgent()).thenReturn(agent);
        when(visit.getStatut()).thenReturn("ANNULEE");

        assertThrows(IllegalStateException.class, () -> service.complete(12L, "Notes"));
        verify(visit, never()).setCompteRendu(anyString());
    }

    @Test
    void rescheduleExcludesCurrentVisitAndResetsReminder() {
        Visite visit = ownedPlannedVisit();
        when(countQuery.getSingleResult()).thenReturn(0L, 9L);
        LocalDateTime start = LocalDateTime.of(2030, 5, 13, 9, 0);
        LocalDateTime end = start.plusHours(1);

        assertEquals(start, service.reschedule(12L, start, end).dateDebut());

        verify(countQuery, org.mockito.Mockito.times(2)).setParameter("excludedVisitId", 12L);
        verify(visit).setDateDebut(start);
        verify(visit).setDateFin(end);
        verify(visit).setRappelEnvoye(false);
        verify(entityManager).flush();
    }

    @Test
    void rescheduleRejectsOccupiedSlot() {
        Visite visit = ownedPlannedVisit();
        when(countQuery.getSingleResult()).thenReturn(1L);

        assertThrows(IllegalStateException.class,
                () -> service.reschedule(12L, request.dateDebut(), request.dateFin()));

        verify(visit, never()).setDateDebut(any());
    }

    @Test
    void rescheduleRejectsEleventhVisitOnNewDay() {
        Visite visit = ownedPlannedVisit();
        when(countQuery.getSingleResult()).thenReturn(0L, 10L);

        assertThrows(IllegalStateException.class,
                () -> service.reschedule(12L, request.dateDebut(), request.dateFin()));

        verify(visit, never()).setDateDebut(any());
    }

    private Visite ownedPlannedVisit() {
        Visite visit = mock(Visite.class);
        when(countQuery.getResultList()).thenReturn(List.of(7L));
        when(entityManager.find(Visite.class, 12L)).thenReturn(visit);
        when(visit.getId()).thenReturn(12L);
        when(visit.getAgent()).thenReturn(agent);
        when(visit.getBien()).thenReturn(bien);
        when(visit.getCandidat()).thenReturn(candidate);
        when(visit.getStatut()).thenReturn("PLANIFIEE");
        return visit;
    }
}
