package com.immogest.web;

import com.immogest.core.dto.DashboardIndicatorsDto;
import com.immogest.core.ejb.DashboardIndicatorsService;
import com.immogest.web.dashboard.DashboardExportGenerator;
import com.immogest.web.dashboard.DashboardReportService;
import com.immogest.web.dashboard.DashboardReportService.CityDistributionDto;
import com.immogest.web.dashboard.DashboardReportService.DashboardFilter;
import com.immogest.web.dashboard.DashboardReportService.DashboardReportDto;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.DashboardServlet;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DashboardAndExportTest {

    @Test
    void rendersScopedReportWithoutWaitingForDuplicateIndicators() throws Exception {
        DashboardReportService reportService = mock(DashboardReportService.class);
        DashboardIndicatorsService asyncService = mock(DashboardIndicatorsService.class);
        DashboardReportDto dto = sampleReport();
        when(reportService.buildReport(eq("user_mgr1"), eq(Role.GESTIONNAIRE), any(DashboardFilter.class)))
                .thenReturn(dto);
        when(asyncService.forCurrentManager()).thenReturn(CompletableFuture.completedFuture(
                new DashboardIndicatorsDto(3L, 1L, 6L, 2L, 4L, 6L, LocalDateTime.now())
        ));

        DashboardServlet servlet = new DashboardServlet(reportService, asyncService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/dashboard");
        when(req.getParameter("ville")).thenReturn("Meknes");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_mgr1", Role.GESTIONNAIRE, "Sara", null));
        when(req.getRequestDispatcher(DashboardServlet.VIEW_DASHBOARD)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("report", dto);
        verify(asyncService, never()).forCurrentManager();
        verify(dispatcher).forward(req, res);
    }

    @Test
    void mainPageNeverWaitsForExternalMetrics() throws Exception {
        DashboardReportService reports = mock(DashboardReportService.class);
        var metrics = mock(com.immogest.web.dashboard.E3DashboardMetricsClient.class);
        when(reports.buildReport(any(), any(), any())).thenReturn(sampleReport());
        DashboardServlet servlet = new DashboardServlet(reports, null, metrics);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/dashboard");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));
        when(req.getRequestDispatcher(DashboardServlet.VIEW_DASHBOARD)).thenReturn(mock(RequestDispatcher.class));
        servlet.service(req, res);
        verify(req).setAttribute("report", sampleReport());
        verifyNoInteractions(metrics);
    }

    @Test
    void metricsEndpointDoesNotRebuildReportAndRejectsUnauthorizedRoles() throws Exception {
        for (String role : List.of(Role.ADMIN, Role.LOCATAIRE)) {
            DashboardReportService reports = mock(DashboardReportService.class);
            var metrics = mock(com.immogest.web.dashboard.E3DashboardMetricsClient.class);
            DashboardServlet servlet = new DashboardServlet(reports, null, metrics);
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getMethod()).thenReturn("GET");
            when(req.getServletPath()).thenReturn("/dashboard/metrics");
            when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                    .thenReturn(new CurrentUserView(true, "user_test", role, "User", null));
            when(req.getRequestDispatcher(anyString())).thenReturn(mock(RequestDispatcher.class));
            servlet.service(req, res);
            verifyNoInteractions(reports);
            if (Role.ADMIN.equals(role)) verify(metrics).fetchSummary(any(), anyString());
            else { verifyNoInteractions(metrics); verify(res).setStatus(403); }
        }
    }

    @Test
    void exportsValidExcelXlsxAndPdfReports() throws Exception {
        DashboardReportService reportService = mock(DashboardReportService.class);
        DashboardReportDto dto = sampleReport();
        when(reportService.buildReport(eq("user_admin"), eq(Role.ADMIN), any())).thenReturn(dto);

        DashboardServlet servlet = new DashboardServlet(reportService, null);

        // XLSX check
        HttpServletRequest xReq = mock(HttpServletRequest.class);
        HttpServletResponse xRes = mock(HttpServletResponse.class);
        ByteArrayOutputStream xlsxBytes = new ByteArrayOutputStream();
        when(xRes.getOutputStream()).thenReturn(streamOf(xlsxBytes));
        when(xReq.getMethod()).thenReturn("GET");
        when(xReq.getServletPath()).thenReturn("/dashboard/export");
        when(xReq.getParameter("format")).thenReturn("xlsx");
        when(xReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));

        servlet.service(xReq, xRes);

        verify(xRes).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        verify(xRes).setHeader("X-Content-Type-Options", "nosniff");
        boolean foundSheet = false;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(xlsxBytes.toByteArray()))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("xl/worksheets/sheet1.xml".equals(entry.getName())) {
                    foundSheet = true;
                    String xml = new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                    assertTrue(xml.contains("Meknes"));
                    assertTrue(xml.contains("60.0"));
                }
            }
        }
        assertTrue(foundSheet, "Generated XLSX must contain xl/worksheets/sheet1.xml");

        // PDF check
        byte[] pdfBytes = DashboardExportGenerator.toPdf(dto);
        assertTrue(pdfBytes.length > 100);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));
    }

    private static DashboardReportDto sampleReport() {
        return new DashboardReportDto(
                3L, 1L, 6L, 0L, 6L, 4L, 2L,
                new BigDecimal("60.0"), new BigDecimal("2400.00"),
                List.of(new CityDistributionDto("Meknes", 10L, 6L, 3L)),
                LocalDateTime.of(2026, 12, 25, 21, 0),
                Role.GESTIONNAIRE
        );
    }

    private static ServletOutputStream streamOf(ByteArrayOutputStream target) {
        return new ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener) {
            }

            @Override
            public void write(int b) {
                target.write(b);
            }
        };
    }
}
