package com.immogest.web;

import com.immogest.core.dto.BienSummaryDto;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.servlet.BienPublicDetailServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.Mockito.*;

class BienPublicDetailServletTest {
    @Test
    void showsAvailablePropertyAndReturns404ForOthers() throws Exception {
        BienSearchService service = mock(BienSearchService.class);
        BienSummaryDto bien = new BienSummaryDto(2L, "APT-2", "APPARTEMENT", "Meknes", null,
                BigDecimal.TEN, 2, BigDecimal.ONE, BigDecimal.ZERO);
        when(service.findAvailable(2)).thenReturn(Optional.of(bien));
        BienPublicDetailServlet servlet = new BienPublicDetailServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getPathInfo()).thenReturn("/2");
        when(req.getRequestDispatcher(BienPublicDetailServlet.VIEW)).thenReturn(dispatcher);
        servlet.service(req, res);
        verify(req).setAttribute("bien", bien);
        verify(dispatcher).forward(req, res);

        HttpServletRequest missingReq = mock(HttpServletRequest.class);
        HttpServletResponse missingRes = mock(HttpServletResponse.class);
        when(missingReq.getMethod()).thenReturn("GET");
        when(missingReq.getPathInfo()).thenReturn("/3");
        servlet.service(missingReq, missingRes);
        verify(missingRes).sendError(404);
    }

    @Test
    void managerActionIsShownOnlyWhenPortfolioAllowsIt() throws Exception {
        BienSearchService service = mock(BienSearchService.class);
        BienSummaryDto bien = new BienSummaryDto(2L, "APT-2", "APPARTEMENT", "Meknes", null,
                BigDecimal.TEN, 2, BigDecimal.ONE, BigDecimal.ZERO);
        when(service.findAvailable(2)).thenReturn(Optional.of(bien));
        when(service.canManage(2)).thenReturn(false);
        BienPublicDetailServlet servlet = new BienPublicDetailServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getPathInfo()).thenReturn("/2");
        when(req.isUserInRole("GESTIONNAIRE")).thenReturn(true);
        when(req.getRequestDispatcher(BienPublicDetailServlet.VIEW)).thenReturn(dispatcher);
        servlet.service(req, res);
        verify(req).setAttribute("canManageBien", false);
        verify(dispatcher).forward(req, res);
        verify(service).canManage(2);
    }
}
