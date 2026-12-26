package com.immogest.web;

import com.immogest.core.dto.AssignmentDto;
import com.immogest.core.dto.BienDetailsDto;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.dto.LeaseDraftRequest;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.dto.RentRevisionDto;
import com.immogest.core.ejb.BienManagementService;
import com.immogest.core.ejb.InspectionService;
import com.immogest.core.ejb.LeaseDraftService;
import com.immogest.core.ejb.LeaseQueryService;
import com.immogest.core.ejb.LeaseRevisionService;
import com.immogest.core.ejb.LeaseTerminationService;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.core.ejb.PdfGenerationService;
import com.immogest.core.ejb.PropertyAssignmentService;
import com.immogest.core.ejb.PropertyTypeCache;
import com.immogest.web.servlet.BienManagementServlet;
import com.immogest.web.servlet.LeaseAndInspectionServlet;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PropertyAssignmentAndLeaseLifecycleTest {

    @Test
    void assignsPropertyAndRedirectsWithAssignmentDtoInSession() throws Exception {
        BienManagementService mgmt = mock(BienManagementService.class);
        PropertyAssignmentService assign = mock(PropertyAssignmentService.class);
        LeaseDraftService draft = mock(LeaseDraftService.class);
        AssignmentDto dto = new AssignmentDto(42L, 9L, 19L, LocalDateTime.of(2026, 12, 28, 12, 0), 2);
        when(assign.assign(42L, 9L, 3)).thenReturn(dto);

        BienManagementServlet servlet = new BienManagementServlet(
                mgmt, mock(OwnerMandateService.class), mock(PropertyTypeCache.class), assign, draft);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/42/attribution");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("candidatureId")).thenReturn("9");
        when(req.getParameter("expectedVersion")).thenReturn("3");

        servlet.service(req, res);

        verify(assign).assign(42L, 9L, 3);
        verify(res).sendRedirect("/immogest/gestion/biens/42");
    }

    @Test
    void createsLeaseDraftForReservedPropertyAndRedirectsToLeaseDetail() throws Exception {
        BienManagementService mgmt = mock(BienManagementService.class);
        PropertyAssignmentService assign = mock(PropertyAssignmentService.class);
        LeaseDraftService draft = mock(LeaseDraftService.class);
        when(draft.create(any(LeaseDraftRequest.class))).thenReturn(new LeaseDto(
                88L, "BAIL-2026-88", 42L, 9L, 19L,
                LocalDate.of(2027, 1, 1), LocalDate.of(2028, 1, 1),
                new BigDecimal("4000"), new BigDecimal("150"), new BigDecimal("4000"),
                new BigDecimal("2.50"), "EN_ATTENTE_SIGNATURE"
        ));

        BienManagementServlet servlet = new BienManagementServlet(mgmt, null, null, assign, draft);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/42/bail");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("candidatureId")).thenReturn("9");
        when(req.getParameter("expectedVersion")).thenReturn("4");
        when(req.getParameter("reference")).thenReturn("BAIL-2026-88");
        when(req.getParameter("dateDebut")).thenReturn("2027-01-01");
        when(req.getParameter("dateFin")).thenReturn("2028-01-01");
        when(req.getParameter("depotGarantie")).thenReturn("4000.00");
        when(req.getParameter("indiceRevisionPercent")).thenReturn("2.50");

        servlet.service(req, res);

        verify(draft).create(any(LeaseDraftRequest.class));
        verify(res).sendRedirect("/immogest/gestion/baux/88");
    }

    @Test
    void handlesOptimisticLock409OnAssignmentAndReloadsProperty() throws Exception {
        BienManagementService mgmt = mock(BienManagementService.class);
        PropertyAssignmentService assign = mock(PropertyAssignmentService.class);
        when(assign.assign(42L, 9L, 1)).thenThrow(new OptimisticLockException("stale"));
        when(mgmt.get(42L)).thenReturn(new BienDetailsDto(
                42L, "APT-42", "APPARTEMENT", 10L, 11L, 1L, null,
                "1 rue", "Meknes", null, null, new BigDecimal("50"), 2,
                new BigDecimal("4000"), new BigDecimal("150"), "RESERVE", 2,
                1, true, false, null, null, null, null
        ));

        BienManagementServlet servlet = new BienManagementServlet(mgmt, null, null, assign, null);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/42/attribution");
        when(req.getParameter("candidatureId")).thenReturn("9");
        when(req.getParameter("expectedVersion")).thenReturn("1");
        when(req.getRequestDispatcher(BienManagementServlet.VIEW_DETAIL)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_CONFLICT);
        verify(req).setAttribute("hasConflictError", true);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void revisesAndTerminatesLeaseWithPrg() throws Exception {
        LeaseQueryService query = mock(LeaseQueryService.class);
        InspectionService edl = mock(InspectionService.class);
        PdfGenerationService pdf = mock(PdfGenerationService.class);
        LeaseRevisionService rev = mock(LeaseRevisionService.class);
        LeaseTerminationService term = mock(LeaseTerminationService.class);

        when(rev.revise(3L, 1, LocalDate.of(2027, 3, 2), new BigDecimal("4100.00")))
                .thenReturn(new RentRevisionDto(3L, new BigDecimal("4000.00"), new BigDecimal("4100.00"),
                        new BigDecimal("2.50"), LocalDate.of(2027, 3, 2), 2));
        when(term.terminate(3L, 2, LocalDate.of(2027, 6, 30)))
                .thenReturn(new LeaseDto(3L, "BAIL-003", 42L, 9L, 19L,
                        LocalDate.of(2026, 3, 1), LocalDate.of(2027, 6, 30),
                        new BigDecimal("4100.00"), new BigDecimal("150.00"),
                        new BigDecimal("4000.00"), new BigDecimal("2.50"), "RESILIE"));

        LeaseAndInspectionServlet servlet = new LeaseAndInspectionServlet(query, edl, pdf, rev, term);
        HttpSession session = mockSession();

        HttpServletRequest revReq = mock(HttpServletRequest.class);
        HttpServletResponse revRes = mock(HttpServletResponse.class);
        when(revReq.getMethod()).thenReturn("POST");
        when(revReq.getPathInfo()).thenReturn("/3/revision");
        when(revReq.getContextPath()).thenReturn("/immogest");
        when(revReq.getSession(true)).thenReturn(session);
        when(revReq.getParameter("revisionDate")).thenReturn("2027-03-02");
        when(revReq.getParameter("newRent")).thenReturn("4100.00");
        when(revReq.getParameter("expectedVersion")).thenReturn("1");

        servlet.service(revReq, revRes);
        verify(rev).revise(3L, 1, LocalDate.of(2027, 3, 2), new BigDecimal("4100.00"));
        verify(revRes).sendRedirect("/immogest/gestion/baux/3");

        HttpServletRequest tReq = mock(HttpServletRequest.class);
        HttpServletResponse tRes = mock(HttpServletResponse.class);
        when(tReq.getMethod()).thenReturn("POST");
        when(tReq.getPathInfo()).thenReturn("/3/resiliation");
        when(tReq.getContextPath()).thenReturn("/immogest");
        when(tReq.getSession(true)).thenReturn(session);
        when(tReq.getParameter("effectiveDate")).thenReturn("2027-06-30");
        when(tReq.getParameter("expectedVersion")).thenReturn("2");

        servlet.service(tReq, tRes);
        verify(term).terminate(3L, 2, LocalDate.of(2027, 6, 30));
        verify(tRes).sendRedirect("/immogest/gestion/baux/3");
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
