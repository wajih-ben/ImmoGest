package com.immogest.web;

import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.BienSummaryDto;
import com.immogest.core.ejb.ApplicationDraftService;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.core.ejb.ApplicationOverrideService;
import com.immogest.web.servlet.ApplicationDraftServlet;
import com.immogest.web.servlet.ApplicationOverrideServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ApplicationAndOverrideServletTest {

    @Test
    void tenantSeesSelectedPropertyInformationWithoutEnteringItsId() throws Exception {
        BienSearchService search = mock(BienSearchService.class);
        BienSummaryDto bien = new BienSummaryDto(36L, "APT-36", "APPARTEMENT", "Meknes", "Centre",
                new BigDecimal("58"), 2, new BigDecimal("4000"), BigDecimal.ZERO);
        when(search.findAvailable(36)).thenReturn(Optional.of(bien));
        ApplicationDraftServlet servlet = new ApplicationDraftServlet(() -> mock(ApplicationDraftService.class), search);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getParameter("bienId")).thenReturn("36");
        when(req.getRequestDispatcher(ApplicationDraftServlet.VIEW_APPLICATION)).thenReturn(dispatcher);
        servlet.service(req, res);
        verify(req).setAttribute("selectedBien", bien);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void stagedApplicationReusesSingleStatefulBeanAcrossStartGuarantorAndSubmitThenCloses() throws Exception {
        ApplicationDraftService draftBean = mock(ApplicationDraftService.class);
        when(draftBean.start(42L, new BigDecimal("12000.00"))).thenReturn(
                new ApplicationDto(100L, 42L, 9L, new BigDecimal("12000.00"), false, "BROUILLON"));
        when(draftBean.setGuarantor(true, "Karim", new BigDecimal("18000.00"))).thenReturn(
                new ApplicationDto(100L, 42L, 9L, new BigDecimal("12000.00"), true, "BROUILLON"));
        when(draftBean.submit()).thenReturn(
                new ApplicationDto(100L, 42L, 9L, new BigDecimal("12000.00"), true, "SOUMISE"));

        int[] lookupCalls = {0};
        ApplicationDraftServlet servlet = new ApplicationDraftServlet(() -> {
            lookupCalls[0]++;
            return draftBean;
        });
        HttpSession session = mockSession();

        // Step 1: start
        HttpServletRequest sReq = mock(HttpServletRequest.class);
        HttpServletResponse sRes = mock(HttpServletResponse.class);
        when(sReq.getMethod()).thenReturn("POST");
        when(sReq.getContextPath()).thenReturn("/immogest");
        when(sReq.getSession(true)).thenReturn(session);
        when(sReq.getParameter("action")).thenReturn("start");
        when(sReq.getParameter("bienId")).thenReturn("42");
        when(sReq.getParameter("revenusFoyer")).thenReturn("12000.00");

        servlet.service(sReq, sRes);
        verify(draftBean).start(42L, new BigDecimal("12000.00"));
        verify(sRes).sendRedirect("/immogest/locataire/candidature");

        // Step 2: setGuarantor (must reuse the exact same EJB instance in session)
        HttpServletRequest gReq = mock(HttpServletRequest.class);
        HttpServletResponse gRes = mock(HttpServletResponse.class);
        when(gReq.getMethod()).thenReturn("POST");
        when(gReq.getContextPath()).thenReturn("/immogest");
        when(gReq.getSession(true)).thenReturn(session);
        when(gReq.getParameter("action")).thenReturn("guarantor");
        when(gReq.getParameter("aGarant")).thenReturn("true");
        when(gReq.getParameter("nomGarant")).thenReturn("Karim");
        when(gReq.getParameter("revenusGarant")).thenReturn("18000.00");

        servlet.service(gReq, gRes);
        verify(draftBean).setGuarantor(true, "Karim", new BigDecimal("18000.00"));
        assertEquals(1, lookupCalls[0]);

        // Step 3: submit & close
        HttpServletRequest subReq = mock(HttpServletRequest.class);
        HttpServletResponse subRes = mock(HttpServletResponse.class);
        when(subReq.getMethod()).thenReturn("POST");
        when(subReq.getContextPath()).thenReturn("/immogest");
        when(subReq.getSession(false)).thenReturn(session);
        when(subReq.getSession(true)).thenReturn(session);
        when(subReq.getParameter("action")).thenReturn("submit");

        servlet.service(subReq, subRes);
        verify(draftBean).submit();
        verify(draftBean).close();
        assertNull(session.getAttribute(ApplicationDraftServlet.SESSION_EJB_KEY));
        assertEquals("SOUMISE", ((ApplicationDto) session.getAttribute(ApplicationDraftServlet.SESSION_DTO_KEY)).statut());
    }

    @Test
    void displaysUnpaidRentBlockErrorWithoutCallingClosePrematurely() throws Exception {
        ApplicationDraftService draftBean = mock(ApplicationDraftService.class);
        when(draftBean.start(42L, new BigDecimal("9000")))
                .thenThrow(new IllegalStateException("Candidate is blocked for unpaid rent"));

        ApplicationDraftServlet servlet = new ApplicationDraftServlet(() -> draftBean);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(true)).thenReturn(session);
        when(req.getSession(false)).thenReturn(session);
        when(req.getParameter("action")).thenReturn("start");
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("revenusFoyer")).thenReturn("9000");
        when(req.getRequestDispatcher(ApplicationDraftServlet.VIEW_APPLICATION)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute("formErrorDetail", "Candidate is blocked for unpaid rent");
        verify(dispatcher).forward(req, res);
    }

    @Test
    void managerOverrideForcesBlockedApplicationAndRedirects() throws Exception {
        ApplicationOverrideService overrideService = mock(ApplicationOverrideService.class);
        when(overrideService.force(100L, "Garant bancaire solide"))
                .thenReturn(new ApplicationDto(100L, 42L, 9L, new BigDecimal("8000"), true, "FORCEE"));

        ApplicationOverrideServlet servlet = new ApplicationOverrideServlet(overrideService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("candidatureId")).thenReturn("100");
        when(req.getParameter("justification")).thenReturn("Garant bancaire solide");

        servlet.service(req, res);

        verify(overrideService).force(100L, "Garant bancaire solide");
        verify(res).sendRedirect("/immogest/gestion/candidatures/forcage");
    }

    @Test
    void managerOverrideRejectsBlankJustificationWithoutCallingEjb() throws Exception {
        ApplicationOverrideService overrideService = mock(ApplicationOverrideService.class);
        ApplicationOverrideServlet servlet = new ApplicationOverrideServlet(overrideService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getParameter("candidatureId")).thenReturn("100");
        when(req.getParameter("justification")).thenReturn("   ");
        when(req.getRequestDispatcher(ApplicationOverrideServlet.VIEW_OVERRIDE)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(overrideService, never()).force(anyLong(), anyString());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(dispatcher).forward(req, res);
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        doAnswer(inv -> attrs.remove(inv.getArgument(0)))
                .when(session).removeAttribute(anyString());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
