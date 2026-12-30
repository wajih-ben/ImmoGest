package com.immogest.web.servlet;

import com.immogest.core.dto.DownloadDto;
import com.immogest.core.ejb.DashboardIndicatorsService;
import com.immogest.web.dashboard.DashboardExportGenerator;
import com.immogest.web.dashboard.DashboardReportService;
import com.immogest.web.dashboard.DashboardReportService.DashboardFilter;
import com.immogest.web.dashboard.DashboardReportService.DashboardReportDto;
import com.immogest.web.dashboard.E3DashboardMetricsClient;
import com.immogest.web.filter.EncodingAndCorrelationFilter;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.UiReferenceService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * F-30 / F-31 / F-32 reporting dashboard, dynamic filters, SVG charts, and Excel/PDF exports.
 * Routes: GET /dashboard, GET /dashboard/export?format=xlsx|pdf
 */
@WebServlet(urlPatterns = {"/dashboard", "/dashboard/export", "/dashboard/metrics"})
public class DashboardServlet extends HttpServlet {

    public static final String VIEW_DASHBOARD = "/WEB-INF/jsp/dashboard/index.jsp";

    @EJB
    private DashboardReportService reportService;

    @EJB
    private E3DashboardMetricsClient e3MetricsClient;

    @EJB
    private UiReferenceService references;

    public DashboardServlet() {
    }

    public DashboardServlet(DashboardReportService reportService, DashboardIndicatorsService indicatorsService) {
        this.reportService = reportService;

    }

    public DashboardServlet(DashboardReportService reportService, DashboardIndicatorsService indicatorsService,
                            E3DashboardMetricsClient metricsClient) {
        this(reportService, indicatorsService);
        this.e3MetricsClient = metricsClient;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        CurrentUserView user = currentUser(request);
        if (!user.authenticated()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return;
        }

        if (!java.util.Set.of(Role.ADMIN, Role.GESTIONNAIRE, Role.PROPRIETAIRE, Role.COMPTABLE).contains(user.role())) {
            WebErrorSupport.handle(request, response, new SecurityException("Dashboard role required"));
            return;
        }
        if ("/dashboard/metrics".equals(request.getServletPath())) {
            String jwt = extractJwt(request);
            String correlationId = String.valueOf(request.getAttribute(EncodingAndCorrelationFilter.ATTR_CORRELATION_ID));
            request.setAttribute("e3Summary", com.immogest.web.support.RequestPerformance.measure("external", () ->
                    e3MetricsClient.fetchSummary(jwt, correlationId)));
            response.setHeader("Cache-Control", "no-store");
            com.immogest.web.support.RequestPerformance.render(request, response, "/WEB-INF/jsp/dashboard/metrics.jsp");
            return;
        }

        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String ville = capture(values, "ville", request.getParameter("ville"));
        String mgrRaw = capture(values, "gestionnaireId", request.getParameter("gestionnaireId"));
        String ownerRaw = capture(values, "proprietaireId", request.getParameter("proprietaireId"));
        String startRaw = capture(values, "dateDebut", request.getParameter("dateDebut"));
        String endRaw = capture(values, "dateFin", request.getParameter("dateFin"));

        Long mgrId = FormInputs.longId("gestionnaireId", mgrRaw, false, errors);
        Long ownerId = FormInputs.longId("proprietaireId", ownerRaw, false, errors);
        LocalDate dateDebut = FormInputs.localDate("dateDebut", startRaw, false, errors);
        LocalDate dateFin = FormInputs.localDate("dateFin", endRaw, false, errors);
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            errors.put("dateFin", "owner.error.mandate_dates");
        }

        DashboardFilter filter = new DashboardFilter(ville, mgrId, ownerId, dateDebut, dateFin);

        if ("/dashboard/export".equals(request.getServletPath())) {
            handleExport(request, response, user, filter, errors);
            return;
        }

        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        if (references != null) {
            if (Role.ADMIN.equals(user.role()) || Role.COMPTABLE.equals(user.role())) {
                request.setAttribute("managerChoices", references.managers());
            }
            if (!Role.PROPRIETAIRE.equals(user.role())) {
                request.setAttribute("ownerChoices", references.owners());
            }
        }

        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("hasValidationError", Boolean.TRUE);
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_DASHBOARD);
            return;
        }

        try {
            DashboardReportDto report = com.immogest.web.support.RequestPerformance.measure("dashboard-sql", () -> reportService.buildReport(user.subject(), user.role(), filter));
            request.setAttribute("report", report);
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_DASHBOARD);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleExport(HttpServletRequest request, HttpServletResponse response,
                              CurrentUserView user, DashboardFilter filter,
                              Map<String, String> errors) throws ServletException, IOException {
        if (!errors.isEmpty()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        String format = FormInputs.trimToNull(request.getParameter("format"));
        if (format == null) {
            format = "pdf";
        }
        try {
            DashboardReportDto report = com.immogest.web.support.RequestPerformance.measure("dashboard-sql", () -> reportService.buildReport(user.subject(), user.role(), filter));
            DownloadDto download;
            if ("xlsx".equalsIgnoreCase(format)) {
                download = new DownloadDto(
                        "rapport-immogest.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        DashboardExportGenerator.toExcelXlsx(report)
                );
            } else if ("pdf".equalsIgnoreCase(format)) {
                download = new DownloadDto(
                        "rapport-immogest.pdf",
                        "application/pdf",
                        DashboardExportGenerator.toPdf(report)
                );
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            PropertyDocumentsServlet.writeDownloadResponse(response, download);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (attr instanceof CurrentUserView view) {
            return view;
        }
        return CurrentUserView.anonymous();
    }

    private static String extractJwt(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = auth.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        if (request.getCookies() != null) {
            for (var c : request.getCookies()) {
                if (ClerkJwtAuthenticationMechanism.CLERK_SESSION_COOKIE.equals(c.getName())
                        && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue().trim();
                }
            }
        }
        return null;
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return FormInputs.trimToNull(raw);
    }
}
