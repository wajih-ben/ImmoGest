package com.immogest.web;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.BienDetailsDto;
import com.immogest.core.dto.BienUpdateRequest;
import com.immogest.core.ejb.BienManagementService;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.core.ejb.PropertyTypeCache;
import com.immogest.web.servlet.BienManagementServlet;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BienManagementServletTest {

    @Test
    void createsSubsequentPropertyForExistingOwnerWithPrg() throws Exception {
        BienManagementService service = mock(BienManagementService.class);
        OwnerMandateService owners = mock(OwnerMandateService.class);
        PropertyTypeCache cache = mock(PropertyTypeCache.class);
        when(service.create(any())).thenReturn(55L);

        BienManagementServlet servlet = new BienManagementServlet(service, owners, cache);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/nouveau");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("proprietaireId")).thenReturn("10");
        when(req.getParameter("reference")).thenReturn("VILLA-55");
        when(req.getParameter("type")).thenReturn("MAISON");
        when(req.getParameter("rue")).thenReturn("12 avenue Royale");
        when(req.getParameter("ville")).thenReturn("Meknes");
        when(req.getParameter("surface")).thenReturn("160");
        when(req.getParameter("nbPieces")).thenReturn("5");
        when(req.getParameter("loyerBase")).thenReturn("9500");
        when(req.getParameter("charges")).thenReturn("0");
        when(req.getParameter("surfaceJardin")).thenReturn("40");
        when(req.getParameter("garage")).thenReturn("true");

        servlet.service(req, res);

        ArgumentCaptor<BienCreateRequest> captor = ArgumentCaptor.forClass(BienCreateRequest.class);
        verify(service).create(captor.capture());
        assertEquals(10L, captor.getValue().proprietaireId());
        assertEquals("MAISON", captor.getValue().type());
        assertEquals(new BigDecimal("40"), captor.getValue().surfaceJardin());
        assertEquals(Boolean.TRUE, captor.getValue().garage());
        verify(res).sendRedirect("/immogest/gestion/biens/55");
    }

    @Test
    void returns409AndReloadsFreshDetailsOnOptimisticLockConflict() throws Exception {
        BienManagementService service = mock(BienManagementService.class);
        OwnerMandateService owners = mock(OwnerMandateService.class);
        PropertyTypeCache cache = mock(PropertyTypeCache.class);

        doThrow(new OptimisticLockException("stale")).when(service).update(eq(42L), any(BienUpdateRequest.class));
        BienDetailsDto fresh = new BienDetailsDto(
                42L, "APT-42", "APPARTEMENT", 10L, 11L, 1L, null,
                "1 rue Neuve", "Meknes", "Centre", "50000",
                new BigDecimal("60"), 3, new BigDecimal("4200"), new BigDecimal("150"),
                "DISPONIBLE", 4, 2, true, false, null, null, null, null
        );
        when(service.get(42L)).thenReturn(fresh);

        BienManagementServlet servlet = new BienManagementServlet(service, owners, cache);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/42");
        when(req.getParameter("rue")).thenReturn("1 rue Ancienne");
        when(req.getParameter("ville")).thenReturn("Meknes");
        when(req.getParameter("surface")).thenReturn("58");
        when(req.getParameter("nbPieces")).thenReturn("2");
        when(req.getParameter("loyerBase")).thenReturn("4000");
        when(req.getParameter("charges")).thenReturn("150");
        when(req.getParameter("expectedVersion")).thenReturn("3");
        when(req.getRequestDispatcher(BienManagementServlet.VIEW_DETAIL)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_CONFLICT);
        verify(req).setAttribute("hasConflictError", true);
        verify(req).setAttribute("bien", fresh);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void returns403WhenPortfolioAccessDenied() throws Exception {
        BienManagementService service = mock(BienManagementService.class);
        when(service.get(999L)).thenThrow(new SecurityException("Property outside manager portfolio"));

        BienManagementServlet servlet = new BienManagementServlet(service, null, null);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getPathInfo()).thenReturn("/999");
        when(req.getRequestDispatcher("/WEB-INF/jsp/error/403.jsp")).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void archivesPropertyWithExpectedVersionAndRedirects() throws Exception {
        BienManagementService service = mock(BienManagementService.class);
        BienManagementServlet servlet = new BienManagementServlet(service, null, null);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/42/archivage");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("expectedVersion")).thenReturn("4");

        servlet.service(req, res);

        verify(service).archive(42L, 4);
        verify(res).sendRedirect("/immogest/gestion/biens/42");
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
