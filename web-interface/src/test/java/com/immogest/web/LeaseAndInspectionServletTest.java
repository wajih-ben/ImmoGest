package com.immogest.web;

import com.immogest.core.dto.GeneratedPdfDto;
import com.immogest.core.dto.InspectionCreateRequest;
import com.immogest.core.dto.InspectionDto;
import com.immogest.core.dto.InspectionLineRequest;
import com.immogest.core.dto.InspectionUpdateRequest;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.ejb.InspectionService;
import com.immogest.core.ejb.LeaseQueryService;
import com.immogest.core.ejb.PdfGenerationService;
import com.immogest.web.servlet.LeaseAndInspectionServlet;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LeaseAndInspectionServletTest {

    @Test
    void createsInspectionWithRoomLinesAndBailVersionThenRedirects() throws Exception {
        LeaseQueryService leaseService = mock(LeaseQueryService.class);
        InspectionService edlService = mock(InspectionService.class);
        PdfGenerationService pdfService = mock(PdfGenerationService.class);

        when(edlService.create(any())).thenReturn(new InspectionDto(
                15L, 3L, 2, "ENTREE", LocalDate.of(2026, 3, 1), "RAS",
                List.of(new InspectionLineRequest("Salon", "Sol", "BON", null))
        ));

        LeaseAndInspectionServlet servlet = new LeaseAndInspectionServlet(leaseService, edlService, pdfService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/3/etats-des-lieux");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("typeEdl")).thenReturn("ENTREE");
        when(req.getParameter("dateEdl")).thenReturn("2026-03-01");
        when(req.getParameter("observations")).thenReturn("RAS");
        when(req.getParameter("expectedBailVersion")).thenReturn("1");
        when(req.getParameterValues("piece")).thenReturn(new String[]{"Salon"});
        when(req.getParameterValues("element")).thenReturn(new String[]{"Sol"});
        when(req.getParameterValues("etat")).thenReturn(new String[]{"BON"});
        when(req.getParameterValues("commentaire")).thenReturn(new String[]{""});

        servlet.service(req, res);

        ArgumentCaptor<InspectionCreateRequest> captor = ArgumentCaptor.forClass(InspectionCreateRequest.class);
        verify(edlService).create(captor.capture());
        assertEquals(3L, captor.getValue().bailId());
        assertEquals(1, captor.getValue().expectedBailVersion());
        assertEquals("ENTREE", captor.getValue().typeEdl());
        assertEquals(1, captor.getValue().lignes().size());
        verify(res).sendRedirect("/immogest/gestion/baux/3/etats-des-lieux/15");
    }

    @Test
    void handlesStaleLeaseVersionConflictOnInspectionUpdateWith409() throws Exception {
        LeaseQueryService leaseService = mock(LeaseQueryService.class);
        InspectionService edlService = mock(InspectionService.class);
        PdfGenerationService pdfService = mock(PdfGenerationService.class);

        when(edlService.update(any(InspectionUpdateRequest.class))).thenThrow(new OptimisticLockException("stale"));
        InspectionDto fresh = new InspectionDto(
                15L, 3L, 5, "ENTREE", LocalDate.of(2026, 3, 1), "RAS",
                List.of(new InspectionLineRequest("Salon", "Sol", "BON", null))
        );
        when(edlService.find(15L)).thenReturn(fresh);

        LeaseAndInspectionServlet servlet = new LeaseAndInspectionServlet(leaseService, edlService, pdfService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/3/etats-des-lieux/15");
        when(req.getParameter("dateEdl")).thenReturn("2026-03-01");
        when(req.getParameter("expectedBailVersion")).thenReturn("4");
        when(req.getParameterValues("piece")).thenReturn(new String[]{"Salon"});
        when(req.getParameterValues("element")).thenReturn(new String[]{"Sol"});
        when(req.getParameterValues("etat")).thenReturn(new String[]{"NEUF"});
        when(req.getParameterValues("commentaire")).thenReturn(new String[]{""});
        when(req.getRequestDispatcher(LeaseAndInspectionServlet.VIEW_INSPECTION_EDIT)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_CONFLICT);
        verify(req).setAttribute("hasConflictError", true);
        verify(req).setAttribute("inspection", fresh);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void generatesLeaseSummaryPdfAndRedirects() throws Exception {
        LeaseQueryService leaseService = mock(LeaseQueryService.class);
        InspectionService edlService = mock(InspectionService.class);
        PdfGenerationService pdfService = mock(PdfGenerationService.class);
        when(pdfService.generateLease(3L)).thenReturn(new GeneratedPdfDto(3L, "bail-3.pdf", 2048L));

        LeaseAndInspectionServlet servlet = new LeaseAndInspectionServlet(leaseService, edlService, pdfService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getPathInfo()).thenReturn("/3/pdf");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);

        servlet.service(req, res);

        verify(pdfService).generateLease(3L);
        verify(res).sendRedirect("/immogest/gestion/baux/3");
    }

    @Test
    void rendersLeaseDetailsView() throws Exception {
        LeaseQueryService leaseService = mock(LeaseQueryService.class);
        InspectionService edlService = mock(InspectionService.class);
        PdfGenerationService pdfService = mock(PdfGenerationService.class);

        when(leaseService.get(3L)).thenReturn(new LeaseDetailsDto(
                3L, "BAIL-003", 42L, 8L, 19L,
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 3, 1),
                new BigDecimal("4000.00"), new BigDecimal("150.00"),
                new BigDecimal("4000.00"), new BigDecimal("2.00"), "ACTIF", 1
        ));
        when(edlService.listForLease(3L)).thenReturn(List.of());

        LeaseAndInspectionServlet servlet = new LeaseAndInspectionServlet(leaseService, edlService, pdfService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getPathInfo()).thenReturn("/3");
        when(req.getRequestDispatcher(LeaseAndInspectionServlet.VIEW_LEASE)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute(eq("lease"), any(LeaseDetailsDto.class));
        verify(dispatcher).forward(req, res);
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
