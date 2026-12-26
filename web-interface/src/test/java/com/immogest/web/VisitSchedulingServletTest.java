package com.immogest.web;

import com.immogest.core.dto.VisitCreateRequest;
import com.immogest.core.dto.VisitDto;
import com.immogest.core.dto.VisitSlotDto;
import com.immogest.core.ejb.VisitSchedulingService;
import com.immogest.web.servlet.VisitSchedulingServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class VisitSchedulingServletTest {

    @Test
    void loadsDailyScheduleAndPropertySlotsWithoutLeakingCandidateOnPropertySlots() throws Exception {
        VisitSchedulingService service = mock(VisitSchedulingService.class);
        LocalDate day = LocalDate.of(2026, 12, 26);
        when(service.dailySchedule(day)).thenReturn(List.of(
                new VisitDto(1L, 42L, 7L, 19L, day.atTime(10, 0), day.atTime(10, 45), "PLANIFIEE"),
                new VisitDto(2L, 43L, 7L, 20L, day.atTime(11, 0), day.atTime(11, 45), "ANNULEE")
        ));
        when(service.propertySchedule(42L, day)).thenReturn(List.of(
                new VisitSlotDto(1L, 7L, day.atTime(10, 0), day.atTime(10, 45), "PLANIFIEE")
        ));

        VisitSchedulingServlet servlet = new VisitSchedulingServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getParameter("day")).thenReturn("2026-12-26");
        when(req.getParameter("propertyBienId")).thenReturn("42");
        when(req.getRequestDispatcher(VisitSchedulingServlet.VIEW_PLANNING)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("dailyCount", 1L);
        verify(req).setAttribute("dailyLimit", 10);
        verify(req).setAttribute(eq("propertySlots"), argThat((List<?> slots) -> slots.size() == 1));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void schedulesVisitAndRedirectsWithPrg() throws Exception {
        VisitSchedulingService service = mock(VisitSchedulingService.class);
        when(service.schedule(any())).thenReturn(new VisitDto(
                5L, 42L, 7L, 19L,
                LocalDateTime.of(2026, 12, 26, 14, 0),
                LocalDateTime.of(2026, 12, 26, 14, 45),
                "PLANIFIEE"
        ));

        VisitSchedulingServlet servlet = new VisitSchedulingServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("candidatId")).thenReturn("19");
        when(req.getParameter("day")).thenReturn("2026-12-26");
        when(req.getParameter("startTime")).thenReturn("14:00");
        when(req.getParameter("endTime")).thenReturn("14:45");

        servlet.service(req, res);

        ArgumentCaptor<VisitCreateRequest> captor = ArgumentCaptor.forClass(VisitCreateRequest.class);
        verify(service).schedule(captor.capture());
        assertEquals(42L, captor.getValue().bienId());
        assertEquals(19L, captor.getValue().candidatId());
        assertEquals(LocalDateTime.of(2026, 12, 26, 14, 0), captor.getValue().dateDebut());
        assertEquals(LocalDateTime.of(2026, 12, 26, 14, 45), captor.getValue().dateFin());
        verify(res).sendRedirect("/immogest/agent/visites?day=2026-12-26");
    }

    @Test
    void rejectsInvertedTimesAndDisplaysDailyCapConflict() throws Exception {
        VisitSchedulingService service = mock(VisitSchedulingService.class);
        VisitSchedulingServlet servlet = new VisitSchedulingServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("candidatId")).thenReturn("19");
        when(req.getParameter("day")).thenReturn("2026-12-26");
        when(req.getParameter("startTime")).thenReturn("15:00");
        when(req.getParameter("endTime")).thenReturn("14:00");
        when(service.dailySchedule(LocalDate.of(2026, 12, 26))).thenReturn(List.of());
        when(req.getRequestDispatcher(VisitSchedulingServlet.VIEW_PLANNING)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(service, never()).schedule(any());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute(eq("fieldErrors"), argThat((Map<?, ?> errors) -> errors.containsKey("endTime")));

        when(req.getParameter("endTime")).thenReturn("15:45");
        when(service.schedule(any())).thenThrow(new IllegalStateException("Agent already has 10 visits on this day"));

        servlet.service(req, res);

        verify(req).setAttribute("formErrorDetail", "Agent already has 10 visits on this day");
    }

    @Test
    void handlesRescheduleCancelAndCompleteActions() throws Exception {
        VisitSchedulingService service = mock(VisitSchedulingService.class);
        VisitSchedulingServlet servlet = new VisitSchedulingServlet(service);
        HttpSession session = mockSession();

        HttpServletRequest rReq = mock(HttpServletRequest.class);
        HttpServletResponse rRes = mock(HttpServletResponse.class);
        when(rReq.getMethod()).thenReturn("POST");
        when(rReq.getPathInfo()).thenReturn("/5/creneau");
        when(rReq.getContextPath()).thenReturn("/immogest");
        when(rReq.getSession(true)).thenReturn(session);
        when(rReq.getParameter("day")).thenReturn("2026-12-27");
        when(rReq.getParameter("startTime")).thenReturn("10:00");
        when(rReq.getParameter("endTime")).thenReturn("10:30");

        servlet.service(rReq, rRes);
        verify(service).reschedule(5L, LocalDateTime.of(2026, 12, 27, 10, 0), LocalDateTime.of(2026, 12, 27, 10, 30));
        verify(rRes).sendRedirect("/immogest/agent/visites?day=2026-12-27");

        HttpServletRequest cReq = mock(HttpServletRequest.class);
        HttpServletResponse cRes = mock(HttpServletResponse.class);
        when(cReq.getMethod()).thenReturn("POST");
        when(cReq.getPathInfo()).thenReturn("/5/annulation");
        when(cReq.getContextPath()).thenReturn("/immogest");
        when(cReq.getSession(true)).thenReturn(session);
        when(cReq.getParameter("day")).thenReturn("2026-12-27");

        servlet.service(cReq, cRes);
        verify(service).cancel(5L);

        HttpServletRequest compReq = mock(HttpServletRequest.class);
        HttpServletResponse compRes = mock(HttpServletResponse.class);
        when(compReq.getMethod()).thenReturn("POST");
        when(compReq.getPathInfo()).thenReturn("/5/compte-rendu");
        when(compReq.getContextPath()).thenReturn("/immogest");
        when(compReq.getSession(true)).thenReturn(session);
        when(compReq.getParameter("day")).thenReturn("2026-12-27");
        when(compReq.getParameter("compteRendu")).thenReturn("Candidat tres interesse");

        servlet.service(compReq, compRes);
        verify(service).complete(5L, "Candidat tres interesse");
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
