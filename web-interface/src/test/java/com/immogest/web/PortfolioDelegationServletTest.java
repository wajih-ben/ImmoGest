package com.immogest.web;

import com.immogest.core.dto.DelegationDto;
import com.immogest.core.ejb.PortfolioDelegationService;
import com.immogest.core.entity.Utilisateur;
import com.immogest.web.servlet.PortfolioDelegationServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F-35 : Tests de la servlet PortfolioDelegationServlet.
 */
class PortfolioDelegationServletTest {

    @Test
    void doGetLoadsDelegationsAndManagersAndForwardsToJsp() throws Exception {
        PortfolioDelegationService service = mock(PortfolioDelegationService.class);
        when(service.listDelegations()).thenReturn(List.of());
        when(service.listActiveManagers()).thenReturn(List.of(new Utilisateur()));

        PortfolioDelegationServlet servlet = new PortfolioDelegationServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getRequestDispatcher(PortfolioDelegationServlet.VIEW_DELEGATIONS)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute(eq("delegations"), any());
        verify(req).setAttribute(eq("managers"), any());
        verify(dispatcher).forward(req, res);
    }

    @Test
    void doPostCreatesAndRevokesDelegationWithPrgRedirect() throws Exception {
        PortfolioDelegationService service = mock(PortfolioDelegationService.class);
        DelegationDto dto = new DelegationDto(
                10L, 7L, "Nadia", 8L, "Youssef",
                LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10), "Conges", true
        );
        when(service.createDelegation(7L, 8L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10), "Conges"))
                .thenReturn(dto);

        PortfolioDelegationServlet servlet = new PortfolioDelegationServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getServletPath()).thenReturn("/gestion/delegations");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("action")).thenReturn("create");
        when(req.getParameter("sourceId")).thenReturn("7");
        when(req.getParameter("targetId")).thenReturn("8");
        when(req.getParameter("dateDebut")).thenReturn("2026-05-01");
        when(req.getParameter("dateFin")).thenReturn("2026-05-10");
        when(req.getParameter("motif")).thenReturn("Conges");

        servlet.service(req, res);
        verify(service).createDelegation(7L, 8L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10), "Conges");
        verify(res).sendRedirect("/immogest/gestion/delegations");

        HttpServletRequest revokeReq = mock(HttpServletRequest.class);
        HttpServletResponse revokeRes = mock(HttpServletResponse.class);
        when(revokeReq.getMethod()).thenReturn("POST");
        when(revokeReq.getContextPath()).thenReturn("/immogest");
        when(revokeReq.getServletPath()).thenReturn("/gestion/delegations");
        when(revokeReq.getSession(true)).thenReturn(session);
        when(revokeReq.getParameter("action")).thenReturn("revoke");
        when(revokeReq.getParameter("delegationId")).thenReturn("10");

        servlet.service(revokeReq, revokeRes);
        verify(service).revokeDelegation(10L);
        verify(revokeRes).sendRedirect(anyString());
    }
}
