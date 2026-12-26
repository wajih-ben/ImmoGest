package com.immogest.web;

import com.immogest.core.dto.DocumentBienDto;
import com.immogest.core.dto.DownloadDto;
import com.immogest.core.dto.PropertyHistoryEntryDto;
import com.immogest.core.ejb.DocumentBienService;
import com.immogest.core.ejb.PrivateDocumentService;
import com.immogest.core.ejb.PropertyHistoryService;
import com.immogest.web.servlet.PropertyDocumentsServlet;
import com.immogest.web.servlet.PropertyHistoryServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import jakarta.ws.rs.ServiceUnavailableException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DocumentsAndHistoryServletTest {

    @Test
    void uploadsValidDiagnosticPdfAndRedirectsWithPrg() throws Exception {
        DocumentBienService docService = mock(DocumentBienService.class);
        PrivateDocumentService dlService = mock(PrivateDocumentService.class);
        when(docService.upload(eq(42L), any(), eq("dpe.pdf"), eq("application/pdf"),
                eq("DIAGNOSTIC"), eq(LocalDate.of(2028, 5, 1))))
                .thenReturn(new DocumentBienDto(7L, 42L, "DIAGNOSTIC", "dpe.pdf",
                        "application/pdf", 512L, LocalDate.of(2028, 5, 1)));

        PropertyDocumentsServlet servlet = new PropertyDocumentsServlet(docService, dlService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();
        Part part = mock(Part.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("categorie")).thenReturn("DIAGNOSTIC");
        when(req.getParameter("dateExpiration")).thenReturn("2028-05-01");
        when(req.getPart("fichier")).thenReturn(part);
        when(part.getSize()).thenReturn(512L);
        when(part.getSubmittedFileName()).thenReturn("../../secret/dpe.pdf");
        when(part.getContentType()).thenReturn("application/pdf");
        when(part.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));

        servlet.service(req, res);

        verify(docService).upload(eq(42L), any(), eq("dpe.pdf"), eq("application/pdf"),
                eq("DIAGNOSTIC"), eq(LocalDate.of(2028, 5, 1)));
        verify(res).sendRedirect("/immogest/gestion/documents?bienId=42");
    }

    @Test
    void rejectsOversizedOrUnsupportedMimeBeforeCallingEjb() throws Exception {
        DocumentBienService docService = mock(DocumentBienService.class);
        PrivateDocumentService dlService = mock(PrivateDocumentService.class);
        when(docService.listForProperty(42L)).thenReturn(List.of());

        PropertyDocumentsServlet servlet = new PropertyDocumentsServlet(docService, dlService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        Part part = mock(Part.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("categorie")).thenReturn("PHOTO");
        when(req.getPart("fichier")).thenReturn(part);
        when(part.getSize()).thenReturn(PropertyDocumentsServlet.MAX_UPLOAD_BYTES + 1);
        when(req.getRequestDispatcher(PropertyDocumentsServlet.VIEW_DOCUMENTS)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(docService, never()).upload(anyLong(), any(), any(), any(), any(), any());
        verify(res).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(req).setAttribute(eq("fieldErrors"), argThat((Map<?, ?> errors) -> errors.containsKey("fichier")));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void privateDownloadSetsAttachmentAndNoSniffHeaders() throws Exception {
        DocumentBienService docService = mock(DocumentBienService.class);
        PrivateDocumentService dlService = mock(PrivateDocumentService.class);
        when(dlService.propertyDocument(9L))
                .thenReturn(new DownloadDto("contrat bail.pdf", "application/pdf", new byte[]{10, 20, 30}));

        PropertyDocumentsServlet servlet = new PropertyDocumentsServlet(docService, dlService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        when(res.getOutputStream()).thenReturn(new ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener) {
            }

            @Override
            public void write(int b) {
                out.write(b);
            }
        });

        when(req.getMethod()).thenReturn("GET");
        when(req.getPathInfo()).thenReturn("/9/telechargement");

        servlet.service(req, res);

        verify(res).setContentType("application/pdf");
        verify(res).setHeader("X-Content-Type-Options", "nosniff");
        verify(res).setHeader(eq("Content-Disposition"), argThat(val ->
                val.startsWith("attachment; filename=\"contrat bail.pdf\"") && val.contains("UTF-8''contrat%20bail.pdf")));
        assertArrayEquals(new byte[]{10, 20, 30}, out.toByteArray());
    }

    @Test
    void historyFallsBackGracefullyWhenE3ServicesAreUnavailable() throws Exception {
        PropertyHistoryService historyService = mock(PropertyHistoryService.class);
        when(historyService.recentHistory(42L, 20, "jwt-token-demo", "corr-1"))
                .thenThrow(mock(ServiceUnavailableException.class));
        when(historyService.coreHistory(42L)).thenReturn(List.of(
                new PropertyHistoryEntryDto("BAIL", 3L, LocalDate.of(2026, 2, 1), "BAIL-003", "ACTIF")
        ));

        PropertyHistoryServlet servlet = new PropertyHistoryServlet(historyService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getParameter("bienId")).thenReturn("42");
        when(req.getParameter("includeE3")).thenReturn("true");
        when(req.getCookies()).thenReturn(new Cookie[]{new Cookie("__session", "jwt-token-demo")});
        when(req.getAttribute("correlationId")).thenReturn("corr-1");
        when(req.getRequestDispatcher(PropertyHistoryServlet.VIEW_HISTORY)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("e3Unavailable", Boolean.TRUE);
        verify(req).setAttribute("historyScope", "CORE_ONLY");
        verify(req).setAttribute(eq("entries"), argThat((List<?> list) -> list.size() == 1));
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
