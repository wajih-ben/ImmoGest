package com.immogest.web;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.dto.BienSummaryDto;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.servlet.BienSearchServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BienSearchServletTest {

    @Test
    void forwardsSearchResultsAndPreservesFiltersInPaginationUrl() throws Exception {
        BienSearchService service = mock(BienSearchService.class);
        BienSummaryDto item = new BienSummaryDto(
                42L, "APT-42", "T2", "Meknès", "Hamria",
                new BigDecimal("58.50"), 2, new BigDecimal("4000.00"), new BigDecimal("150.00")
        );
        when(service.searchAvailable(any()))
                .thenReturn(new BienSearchResultDto(List.of(item), 1L, 0, 20));

        BienSearchServlet servlet = new BienSearchServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getParameter("ville")).thenReturn(" Meknès ");
        when(req.getParameter("type")).thenReturn("T2");
        when(req.getParameter("loyerMax")).thenReturn("4500");
        when(req.getRequestDispatcher(BienSearchServlet.VIEW_LIST)).thenReturn(dispatcher);

        servlet.service(req, res);

        ArgumentCaptor<BienSearchRequest> captor = ArgumentCaptor.forClass(BienSearchRequest.class);
        verify(service).searchAvailable(captor.capture());
        assertEquals("Meknès", captor.getValue().ville());
        assertEquals("T2", captor.getValue().typeCode());
        assertEquals(new BigDecimal("4500"), captor.getValue().loyerMax());
        assertEquals(0, captor.getValue().page());
        assertEquals(20, captor.getValue().pageSize());

        verify(req).setAttribute(eq("paginationBaseUrl"),
                argThat((String url) -> url.startsWith("/immogest/biens?")
                        && url.contains("ville=Mekn")
                        && url.contains("type=T2")
                        && url.contains("loyerMax=4500")));
        verify(req).setAttribute(eq("searchResult"), argThat((BienSearchResultDto dto) ->
                dto.total() == 1L && dto.items().size() == 1));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void rejectsInvalidDecimalAndInvertedBoundsWithoutCallingEjb() throws Exception {
        BienSearchService service = mock(BienSearchService.class);
        BienSearchServlet servlet = new BienSearchServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getParameter("loyerMin")).thenReturn("abc");
        when(req.getParameter("surfaceMin")).thenReturn("100");
        when(req.getParameter("surfaceMax")).thenReturn("50");
        when(req.getParameter("ville")).thenReturn("<script>alert(1)</script>");
        when(req.getRequestDispatcher(BienSearchServlet.VIEW_LIST)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(service, never()).searchAvailable(any());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute("hasValidationError", Boolean.TRUE);
        verify(req).setAttribute(eq("fieldErrors"), argThat((Map<?, ?> errors) ->
                errors.containsKey("loyerMin") && errors.containsKey("surfaceMax")));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void rejectsOutOfRangePaginationWithoutCallingEjb() throws Exception {
        BienSearchService service = mock(BienSearchService.class);
        BienSearchServlet servlet = new BienSearchServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getContextPath()).thenReturn("");
        when(req.getParameter("page")).thenReturn("-1");
        when(req.getParameter("pageSize")).thenReturn("101");
        when(req.getRequestDispatcher(BienSearchServlet.VIEW_LIST)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(service, never()).searchAvailable(any());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute(eq("fieldErrors"), argThat((Map<?, ?> errors) ->
                errors.containsKey("page") && errors.containsKey("pageSize")));
        verify(dispatcher).forward(req, res);
    }
}
