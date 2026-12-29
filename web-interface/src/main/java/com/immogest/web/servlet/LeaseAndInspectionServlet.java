package com.immogest.web.servlet;

import com.immogest.core.dto.GeneratedPdfDto;
import com.immogest.core.dto.InspectionCreateRequest;
import com.immogest.core.dto.InspectionDto;
import com.immogest.core.dto.InspectionLineRequest;
import com.immogest.core.dto.InspectionUpdateRequest;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.dto.RentRevisionDto;
import com.immogest.core.ejb.InspectionService;
import com.immogest.core.ejb.LeaseQueryService;
import com.immogest.core.ejb.LeaseRevisionService;
import com.immogest.core.ejb.LeaseTerminationService;
import com.immogest.core.ejb.PdfGenerationService;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.UiReferenceService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * F-13 / F-14 lease details, entry/exit inspections, and summary PDF generation controller.
 * Routes:
 *   GET  /gestion/baux/{leaseId}
 *   POST /gestion/baux/{leaseId}/pdf
 *   GET/POST /gestion/baux/{leaseId}/etats-des-lieux
 *   GET/POST /gestion/baux/{leaseId}/etats-des-lieux/{inspectionId}
 *   POST /gestion/baux/{leaseId}/etats-des-lieux/{inspectionId}/pdf
 */
@WebServlet("/gestion/baux/*")
public class LeaseAndInspectionServlet extends HttpServlet {

    public static final String VIEW_LEASE = "/WEB-INF/jsp/gestion/lease-detail.jsp";
    public static final String VIEW_INSPECTIONS = "/WEB-INF/jsp/gestion/inspections.jsp";
    public static final String VIEW_INSPECTION_EDIT = "/WEB-INF/jsp/gestion/inspection-edit.jsp";
    public static final String SESSION_LAST_REVISION = "immogest.lease.lastRevision";

    private static final Set<String> INSPECTION_TYPES = Set.of("ENTREE", "SORTIE");
    private static final Set<String> LINE_CONDITIONS = Set.of("NEUF", "BON", "USAGE", "DEGRADE");

    @EJB
    private LeaseQueryService leaseQueryService;

    @EJB
    private InspectionService inspectionService;

    @EJB
    private PdfGenerationService pdfGenerationService;

    @EJB
    private LeaseRevisionService leaseRevisionService;

    @EJB
    private LeaseTerminationService leaseTerminationService;

    @EJB
    private UiReferenceService references;

    public LeaseAndInspectionServlet() {
    }

    public LeaseAndInspectionServlet(LeaseQueryService leaseQueryService,
                                     InspectionService inspectionService,
                                     PdfGenerationService pdfGenerationService) {
        this(leaseQueryService, inspectionService, pdfGenerationService, null, null);
    }

    public LeaseAndInspectionServlet(LeaseQueryService leaseQueryService,
                                     InspectionService inspectionService,
                                     PdfGenerationService pdfGenerationService,
                                     LeaseRevisionService leaseRevisionService,
                                     LeaseTerminationService leaseTerminationService) {
        this.leaseQueryService = leaseQueryService;
        this.inspectionService = inspectionService;
        this.pdfGenerationService = pdfGenerationService;
        this.leaseRevisionService = leaseRevisionService;
        this.leaseTerminationService = leaseTerminationService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        ParsedRoute route = parseRoute(request.getPathInfo());
        if (route == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try {
            switch (route.kind()) {
                case LEASE -> {
                    LeaseDetailsDto lease = leaseQueryService.get(route.leaseId());
                    List<InspectionDto> inspections = inspectionService.listForLease(route.leaseId());
                    var session = request.getSession(false);
                    if (session != null && session.getAttribute(SESSION_LAST_REVISION) instanceof RentRevisionDto rev
                            && Long.valueOf(route.leaseId()).equals(rev.leaseId())) {
                        request.setAttribute("lastRevision", rev);
                        session.removeAttribute(SESSION_LAST_REVISION);
                    }
                    request.setAttribute("lease", lease);
                    bindLeaseLabel(request, lease);
                    request.setAttribute("inspections", inspections);
                    request.setAttribute("fieldErrors", Map.of());
                    request.setAttribute("formValues", Map.of(
                            "revisionDate", LocalDate.now().toString(),
                            "effectiveDate", LocalDate.now().toString()
                    ));
                    request.getRequestDispatcher(VIEW_LEASE).forward(request, response);
                }
                case INSPECTION_LIST -> {
                    LeaseDetailsDto lease = leaseQueryService.get(route.leaseId());
                    List<InspectionDto> inspections = inspectionService.listForLease(route.leaseId());
                    request.setAttribute("lease", lease);
                    bindLeaseLabel(request, lease);
                    request.setAttribute("inspections", inspections);
                    request.setAttribute("formValues", defaultInspectionForm(lease));
                    request.setAttribute("lines", List.of(new InspectionLineRequest("", "", "BON", "")));
                    request.setAttribute("fieldErrors", Map.of());
                    request.getRequestDispatcher(VIEW_INSPECTIONS).forward(request, response);
                }
                case INSPECTION_EDIT -> {
                    InspectionDto inspection = inspectionService.find(route.inspectionId());
                    if (!Long.valueOf(route.leaseId()).equals(inspection.bailId())) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        return;
                    }
                    request.setAttribute("inspection", inspection);
                    bindInspectionLabel(request, inspection);
                    request.setAttribute("formValues", toEditForm(inspection));
                    request.setAttribute("lines", inspection.lignes());
                    request.setAttribute("fieldErrors", Map.of());
                    request.getRequestDispatcher(VIEW_INSPECTION_EDIT).forward(request, response);
                }
                default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ParsedRoute route = parseRoute(request.getPathInfo());
        if (route == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        switch (route.kind()) {
            case LEASE_PDF -> handleGenerateLeasePdf(request, response, route.leaseId());
            case LEASE_REVISION -> handleReviseLease(request, response, route.leaseId());
            case LEASE_TERMINATION -> handleTerminateLease(request, response, route.leaseId());
            case INSPECTION_LIST -> handleCreateInspection(request, response, route.leaseId());
            case INSPECTION_EDIT -> handleUpdateInspection(request, response, route.leaseId(), route.inspectionId());
            case INSPECTION_PDF -> handleGenerateInspectionPdf(request, response, route.leaseId(), route.inspectionId());
            default -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    private void handleGenerateLeasePdf(HttpServletRequest request, HttpServletResponse response, long leaseId)
            throws ServletException, IOException {
        try {
            GeneratedPdfDto pdf = pdfGenerationService.generateLease(leaseId);
            FlashMessages.success(request, "pdf.flash.lease_generated", pdf.fileName());
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, Map.of(), Map.of(), ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleReviseLease(HttpServletRequest request, HttpServletResponse response, long leaseId)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String revDateRaw = capture(values, "revisionDate", request.getParameter("revisionDate"));
        String newRentRaw = capture(values, "newRent", request.getParameter("newRent"));
        String versionRaw = capture(values, "expectedVersion", request.getParameter("expectedVersion"));

        LocalDate revDate = FormInputs.localDate("revisionDate", revDateRaw, true, errors);
        BigDecimal newRent = FormInputs.decimal("newRent", newRentRaw, true, true, 10, errors);
        Integer expectedVersion = FormInputs.integer("expectedVersion", versionRaw, true, 0, Integer.MAX_VALUE, errors);

        if (!errors.isEmpty()) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, errors, null, false);
            return;
        }

        try {
            RentRevisionDto rev = leaseRevisionService.revise(leaseId, expectedVersion, revDate, newRent);
            request.getSession(true).setAttribute(SESSION_LAST_REVISION, rev);
            FlashMessages.success(request, "lease.flash.revised", rev.newRent() + " MAD");
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId);
        } catch (OptimisticLockException ex) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_CONFLICT, Map.of(), Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleTerminateLease(HttpServletRequest request, HttpServletResponse response, long leaseId)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String effDateRaw = capture(values, "effectiveDate", request.getParameter("effectiveDate"));
        String versionRaw = capture(values, "expectedVersion", request.getParameter("expectedVersion"));

        LocalDate effDate = FormInputs.localDate("effectiveDate", effDateRaw, true, errors);
        Integer expectedVersion = FormInputs.integer("expectedVersion", versionRaw, true, 0, Integer.MAX_VALUE, errors);

        if (!errors.isEmpty()) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, errors, null, false);
            return;
        }

        try {
            LeaseDto terminated = leaseTerminationService.terminate(leaseId, expectedVersion, effDate);
            FlashMessages.success(request, "lease.flash.terminated", terminated.reference());
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId);
        } catch (OptimisticLockException ex) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_CONFLICT, Map.of(), Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardLeaseError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void forwardLeaseError(HttpServletRequest request, HttpServletResponse response, long leaseId,
                                   int status, Map<String, String> values, Map<String, String> errors,
                                   String detail, boolean conflict) throws ServletException, IOException {
        try {
            LeaseDetailsDto lease = leaseQueryService.get(leaseId);
            List<InspectionDto> inspections = inspectionService.listForLease(leaseId);
            response.setStatus(status);
            request.setAttribute("lease", lease);
            bindLeaseLabel(request, lease);
            request.setAttribute("inspections", inspections);
            request.setAttribute("formValues", values);
            request.setAttribute("fieldErrors", errors);
            request.setAttribute("hasConflictError", conflict);
            request.setAttribute("hasValidationError", !conflict);
            if (detail != null && !detail.isBlank()) {
                request.setAttribute("formErrorDetail", detail);
            }
            request.getRequestDispatcher(VIEW_LEASE).forward(request, response);
        } catch (RuntimeException inner) {
            WebErrorSupport.handle(request, response, inner);
        }
    }

    private void handleCreateInspection(HttpServletRequest request, HttpServletResponse response, long leaseId)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String typeRaw = capture(values, "typeEdl", request.getParameter("typeEdl"));
        String dateRaw = capture(values, "dateEdl", request.getParameter("dateEdl"));
        String obsRaw = capture(values, "observations", request.getParameter("observations"));
        String versionRaw = capture(values, "expectedBailVersion", request.getParameter("expectedBailVersion"));

        String typeEdl = normalizeType(typeRaw, errors);
        LocalDate dateEdl = FormInputs.localDate("dateEdl", dateRaw, true, errors);
        String observations = FormInputs.optionalText("observations", obsRaw, 5000, errors);
        Integer expectedVersion = FormInputs.integer("expectedBailVersion", versionRaw, true, 0, Integer.MAX_VALUE, errors);
        List<InspectionLineRequest> lines = parseLines(request, errors);

        if (!errors.isEmpty()) {
            forwardCreateError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, lines, errors, null, false);
            return;
        }

        try {
            InspectionDto created = inspectionService.create(
                    new InspectionCreateRequest(leaseId, expectedVersion, typeEdl, dateEdl, observations, lines)
            );
            FlashMessages.success(request, "inspection.flash.created", null);
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId + "/etats-des-lieux/" + created.id());
        } catch (OptimisticLockException ex) {
            forwardCreateError(request, response, leaseId, HttpServletResponse.SC_CONFLICT, null, lines, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardCreateError(request, response, leaseId, HttpServletResponse.SC_BAD_REQUEST, values, lines, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleUpdateInspection(HttpServletRequest request, HttpServletResponse response,
                                        long leaseId, long inspectionId) throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String dateRaw = capture(values, "dateEdl", request.getParameter("dateEdl"));
        String obsRaw = capture(values, "observations", request.getParameter("observations"));
        String versionRaw = capture(values, "expectedBailVersion", request.getParameter("expectedBailVersion"));

        LocalDate dateEdl = FormInputs.localDate("dateEdl", dateRaw, true, errors);
        String observations = FormInputs.optionalText("observations", obsRaw, 5000, errors);
        Integer expectedVersion = FormInputs.integer("expectedBailVersion", versionRaw, true, 0, Integer.MAX_VALUE, errors);
        List<InspectionLineRequest> lines = parseLines(request, errors);

        if (!errors.isEmpty()) {
            forwardEditError(request, response, inspectionId, HttpServletResponse.SC_BAD_REQUEST, values, lines, errors, null, false);
            return;
        }

        try {
            inspectionService.update(
                    new InspectionUpdateRequest(inspectionId, expectedVersion, dateEdl, observations, lines)
            );
            FlashMessages.success(request, "inspection.flash.updated", null);
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId + "/etats-des-lieux/" + inspectionId);
        } catch (OptimisticLockException ex) {
            forwardEditError(request, response, inspectionId, HttpServletResponse.SC_CONFLICT, null, null, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardEditError(request, response, inspectionId, HttpServletResponse.SC_BAD_REQUEST, values, lines, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleGenerateInspectionPdf(HttpServletRequest request, HttpServletResponse response,
                                             long leaseId, long inspectionId) throws ServletException, IOException {
        try {
            GeneratedPdfDto pdf = pdfGenerationService.generateInspection(inspectionId);
            FlashMessages.success(request, "pdf.flash.inspection_generated", pdf.fileName());
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + leaseId + "/etats-des-lieux/" + inspectionId);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardEditError(request, response, inspectionId, HttpServletResponse.SC_BAD_REQUEST, null, null, Map.of(), ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void forwardCreateError(HttpServletRequest request, HttpServletResponse response, long leaseId,
                                    int status, Map<String, String> values, List<InspectionLineRequest> lines,
                                    Map<String, String> errors, String detail, boolean conflict)
            throws ServletException, IOException {
        LeaseDetailsDto lease;
        List<InspectionDto> inspections;
        try {
            lease = leaseQueryService.get(leaseId);
            inspections = inspectionService.listForLease(leaseId);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(status);
        request.setAttribute("lease", lease);
        bindLeaseLabel(request, lease);
        request.setAttribute("inspections", inspections);
        request.setAttribute("formValues", values != null ? values : defaultInspectionForm(lease));
        request.setAttribute("lines", (lines == null || lines.isEmpty())
                ? List.of(new InspectionLineRequest("", "", "BON", "")) : lines);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasConflictError", conflict);
        request.setAttribute("hasValidationError", !conflict);
        if (detail != null && !detail.isBlank()) {
            request.setAttribute("formErrorDetail", detail);
        }
        request.getRequestDispatcher(VIEW_INSPECTIONS).forward(request, response);
    }

    private void forwardEditError(HttpServletRequest request, HttpServletResponse response, long inspectionId,
                                  int status, Map<String, String> values, List<InspectionLineRequest> lines,
                                  Map<String, String> errors, String detail, boolean conflict)
            throws ServletException, IOException {
        InspectionDto fresh;
        try {
            fresh = inspectionService.find(inspectionId);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(status);
        request.setAttribute("inspection", fresh);
        bindInspectionLabel(request, fresh);
        request.setAttribute("formValues", values != null ? values : toEditForm(fresh));
        request.setAttribute("lines", (lines == null || lines.isEmpty()) ? fresh.lignes() : lines);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasConflictError", conflict);
        request.setAttribute("hasValidationError", !conflict);
        if (detail != null && !detail.isBlank()) {
            request.setAttribute("formErrorDetail", detail);
        }
        request.getRequestDispatcher(VIEW_INSPECTION_EDIT).forward(request, response);
    }

    static List<InspectionLineRequest> parseLines(HttpServletRequest request, Map<String, String> errors) {
        String[] pieces = request.getParameterValues("piece");
        String[] elements = request.getParameterValues("element");
        String[] etats = request.getParameterValues("etat");
        String[] commentaires = request.getParameterValues("commentaire");

        if (pieces == null || elements == null || etats == null || pieces.length == 0) {
            errors.put("lignes", "inspection.error.lines_required");
            return List.of();
        }
        int count = pieces.length;
        if (elements.length != count || etats.length != count) {
            errors.put("lignes", "inspection.error.line_invalid");
            return List.of();
        }

        List<InspectionLineRequest> parsed = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String piece = FormInputs.trimToNull(pieces[i]);
            String element = FormInputs.trimToNull(elements[i]);
            String etatRaw = FormInputs.trimToNull(etats[i]);
            String comment = commentaires != null && i < commentaires.length
                    ? FormInputs.trimToNull(commentaires[i]) : null;

            String etat = etatRaw == null ? null : etatRaw.toUpperCase(Locale.ROOT);
            if (piece == null || piece.length() > 100
                    || element == null || element.length() > 100
                    || etat == null || !LINE_CONDITIONS.contains(etat)) {
                errors.put("lignes", "inspection.error.line_invalid");
            }
            parsed.add(new InspectionLineRequest(
                    piece == null ? "" : piece,
                    element == null ? "" : element,
                    etat == null ? "BON" : etat,
                    comment
            ));
        }
        return parsed;
    }

    private static String normalizeType(String raw, Map<String, String> errors) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            errors.put("typeEdl", "form.error.required");
            return null;
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (!INSPECTION_TYPES.contains(upper)) {
            errors.put("typeEdl", "inspection.error.invalid_type");
            return null;
        }
        return upper;
    }

    private static Map<String, String> defaultInspectionForm(LeaseDetailsDto lease) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("typeEdl", "ENTREE");
        map.put("dateEdl", LocalDate.now().toString());
        map.put("expectedBailVersion", lease.version() == null ? "0" : String.valueOf(lease.version()));
        return map;
    }

    private static Map<String, String> toEditForm(InspectionDto dto) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("dateEdl", dto.dateEdl() == null ? "" : dto.dateEdl().toString());
        map.put("observations", FormInputs.safeEcho(dto.observations()));
        map.put("expectedBailVersion", dto.bailVersion() == null ? "0" : String.valueOf(dto.bailVersion()));
        return map;
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return raw;
    }

    enum RouteKind {
        LEASE, LEASE_PDF, LEASE_REVISION, LEASE_TERMINATION, INSPECTION_LIST, INSPECTION_EDIT, INSPECTION_PDF
    }

    record ParsedRoute(RouteKind kind, long leaseId, Long inspectionId) {
    }

    static ParsedRoute parseRoute(String pathInfo) {
        if (pathInfo == null || pathInfo.isBlank()) {
            return null;
        }
        String[] s = pathInfo.replaceAll("^/+|/+$", "").split("/");
        if (s.length == 1) {
            Long id = positive(s[0]);
            return id == null ? null : new ParsedRoute(RouteKind.LEASE, id, null);
        }
        if (s.length == 2 && "pdf".equals(s[1])) {
            Long id = positive(s[0]);
            return id == null ? null : new ParsedRoute(RouteKind.LEASE_PDF, id, null);
        }
        if (s.length == 2 && "revision".equals(s[1])) {
            Long id = positive(s[0]);
            return id == null ? null : new ParsedRoute(RouteKind.LEASE_REVISION, id, null);
        }
        if (s.length == 2 && "resiliation".equals(s[1])) {
            Long id = positive(s[0]);
            return id == null ? null : new ParsedRoute(RouteKind.LEASE_TERMINATION, id, null);
        }
        if (s.length == 2 && "etats-des-lieux".equals(s[1])) {
            Long id = positive(s[0]);
            return id == null ? null : new ParsedRoute(RouteKind.INSPECTION_LIST, id, null);
        }
        if (s.length == 3 && "etats-des-lieux".equals(s[1])) {
            Long leaseId = positive(s[0]);
            Long edlId = positive(s[2]);
            return leaseId != null && edlId != null ? new ParsedRoute(RouteKind.INSPECTION_EDIT, leaseId, edlId) : null;
        }
        if (s.length == 4 && "etats-des-lieux".equals(s[1]) && "pdf".equals(s[3])) {
            Long leaseId = positive(s[0]);
            Long edlId = positive(s[2]);
            return leaseId != null && edlId != null ? new ParsedRoute(RouteKind.INSPECTION_PDF, leaseId, edlId) : null;
        }
        return null;
    }

    private void bindLeaseLabel(HttpServletRequest request, LeaseDetailsDto lease) {
        if (references != null && lease.bienId() != null) {
            request.setAttribute("propertyLabel", references.propertyLabel(lease.bienId()));
        }
    }

    private void bindInspectionLabel(HttpServletRequest request, InspectionDto inspection) {
        if (references != null && inspection.bailId() != null) {
            request.setAttribute("leaseLabel", references.leaseLabel(inspection.bailId()));
        }
    }

    private static Long positive(String raw) {
        try {
            long val = Long.parseLong(raw);
            return val > 0 ? val : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
