package com.immogest.web.servlet;

import com.immogest.core.dto.AssignmentDto;
import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.BienDetailsDto;
import com.immogest.core.dto.BienUpdateRequest;
import com.immogest.core.dto.LeaseDraftRequest;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.core.dto.OwnerPageDto;
import com.immogest.core.dto.PropertyTypeDto;
import com.immogest.core.ejb.BienManagementService;
import com.immogest.core.ejb.LeaseDraftService;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.core.ejb.PropertyAssignmentService;
import com.immogest.core.ejb.PropertyTypeCache;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-01 property creation (subsequent properties), details view, optimistic-locked update, and archive.
 * Routes: /gestion/biens/nouveau, /gestion/biens/{id}, /gestion/biens/{id}/archivage
 */
@WebServlet("/gestion/biens/*")
public class BienManagementServlet extends HttpServlet {

    public static final String VIEW_NEW = "/WEB-INF/jsp/gestion/bien-new.jsp";
    public static final String VIEW_DETAIL = "/WEB-INF/jsp/gestion/bien-detail.jsp";
    public static final String SESSION_LAST_ASSIGNMENT = "immogest.assignment.lastDto";

    @EJB
    private BienManagementService managementService;

    @EJB
    private OwnerMandateService ownerMandateService;

    @EJB
    private PropertyTypeCache propertyTypeCache;

    @EJB
    private PropertyAssignmentService assignmentService;

    @EJB
    private LeaseDraftService leaseDraftService;

    @EJB
    private UiReferenceService references;

    public BienManagementServlet() {
    }

    public BienManagementServlet(BienManagementService managementService,
                                 OwnerMandateService ownerMandateService,
                                 PropertyTypeCache propertyTypeCache) {
        this(managementService, ownerMandateService, propertyTypeCache, null, null);
    }

    public BienManagementServlet(BienManagementService managementService,
                                 OwnerMandateService ownerMandateService,
                                 PropertyTypeCache propertyTypeCache,
                                 PropertyAssignmentService assignmentService,
                                 LeaseDraftService leaseDraftService) {
        this.managementService = managementService;
        this.ownerMandateService = ownerMandateService;
        this.propertyTypeCache = propertyTypeCache;
        this.assignmentService = assignmentService;
        this.leaseDraftService = leaseDraftService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        String path = request.getPathInfo();

        if ("/nouveau".equals(path)) {
            Map<String, String> values = new LinkedHashMap<>();
            values.put("type", "APPARTEMENT");
            values.put("charges", "0");
            String preOwner = FormInputs.trimToNull(request.getParameter("proprietaireId"));
            if (preOwner != null) {
                values.put("proprietaireId", preOwner);
            }
            String preMandate = FormInputs.trimToNull(request.getParameter("mandatId"));
            if (preMandate != null) {
                values.put("mandatId", preMandate);
            }
            request.setAttribute("formValues", values);
            request.setAttribute("fieldErrors", Map.of());
            loadCreateReferenceData(request);
            request.getRequestDispatcher(VIEW_NEW).forward(request, response);
            return;
        }

        Long bienId = parseSingleId(path);
        if (bienId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try {
            BienDetailsDto details = managementService.get(bienId);
            var session = request.getSession(false);
            if (session != null && session.getAttribute(SESSION_LAST_ASSIGNMENT) instanceof AssignmentDto dto
                    && Long.valueOf(bienId).equals(dto.bienId())) {
                request.setAttribute("assignmentDto", dto);
                session.removeAttribute(SESSION_LAST_ASSIGNMENT);
            }
            request.setAttribute("bien", details);
            loadDetailChoices(request, details);
            request.setAttribute("formValues", toUpdateValues(details));
            request.setAttribute("fieldErrors", Map.of());
            request.getRequestDispatcher(VIEW_DETAIL).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();

        if ("/nouveau".equals(path)) {
            handleCreate(request, response);
            return;
        }

        if (path != null && path.endsWith("/archivage")) {
            Long bienId = parseSubActionId(path, "/archivage");
            if (bienId == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            handleArchive(request, response, bienId);
            return;
        }

        if (path != null && path.endsWith("/attribution")) {
            Long bienId = parseSubActionId(path, "/attribution");
            if (bienId == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            handleAssign(request, response, bienId);
            return;
        }

        if (path != null && path.endsWith("/bail")) {
            Long bienId = parseSubActionId(path, "/bail");
            if (bienId == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            handleLeaseDraft(request, response, bienId);
            return;
        }

        Long bienId = parseSingleId(path);
        if (bienId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        handleUpdate(request, response, bienId);
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String ownerSelection = FormInputs.trimToNull(request.getParameter("proprietaireId"));
        boolean firstProperty = ownerSelection != null && ownerSelection.startsWith("account:");
        BienCreateRequest createReq = PropertyAndOwnerFormParser.parsePropertyCreate(request, firstProperty, values, errors);
        Long accountId = null;
        MandateTermsRequest terms = null;
        if (firstProperty) {
            values.put("proprietaireId", FormInputs.safeEcho(ownerSelection));
            accountId = FormInputs.longId("proprietaireId", ownerSelection.substring("account:".length()), true, errors);
            terms = PropertyAndOwnerFormParser.parseMandateTerms(request, values, errors);
        }
        if (!errors.isEmpty() || createReq == null) {
            forwardCreateError(request, response, values, errors, null);
            return;
        }

        try {
            Long createdId = firstProperty
                    ? ownerMandateService.createFirstPropertyForAccount(accountId, terms, createReq).bienId()
                    : managementService.create(createReq);
            FlashMessages.success(request, "property.flash.created", null);
            response.sendRedirect(request.getContextPath() + "/gestion/biens/" + createdId);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardCreateError(request, response, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, long bienId)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String rue = PropertyAndOwnerFormParser.capture(values, "rue", request.getParameter("rue"));
        String ville = PropertyAndOwnerFormParser.capture(values, "ville", request.getParameter("ville"));
        String quartier = PropertyAndOwnerFormParser.capture(values, "quartier", request.getParameter("quartier"));
        String codePostal = PropertyAndOwnerFormParser.capture(values, "codePostal", request.getParameter("codePostal"));
        String surfaceRaw = PropertyAndOwnerFormParser.capture(values, "surface", request.getParameter("surface"));
        String nbPiecesRaw = PropertyAndOwnerFormParser.capture(values, "nbPieces", request.getParameter("nbPieces"));
        String loyerBaseRaw = PropertyAndOwnerFormParser.capture(values, "loyerBase", request.getParameter("loyerBase"));
        String chargesRaw = PropertyAndOwnerFormParser.capture(values, "charges", request.getParameter("charges"));
        String versionRaw = PropertyAndOwnerFormParser.capture(values, "expectedVersion", request.getParameter("expectedVersion"));

        String validRue = FormInputs.requiredText("rue", rue, 255, errors);
        String validVille = FormInputs.requiredText("ville", ville, 100, errors);
        String validQuartier = FormInputs.optionalText("quartier", quartier, 100, errors);
        String validCodePostal = FormInputs.optionalText("codePostal", codePostal, 20, errors);
        BigDecimal surface = FormInputs.decimal("surface", surfaceRaw, true, true, 8, errors);
        Integer nbPieces = FormInputs.integer("nbPieces", nbPiecesRaw, true, 1, 500, errors);
        BigDecimal loyerBase = FormInputs.decimal("loyerBase", loyerBaseRaw, true, true, 10, errors);
        BigDecimal charges = FormInputs.decimal("charges",
                FormInputs.trimToNull(chargesRaw) == null ? "0" : chargesRaw,
                true, false, 10, errors);
        Integer expectedVersion = FormInputs.integer("expectedVersion", versionRaw, true, 0, Integer.MAX_VALUE, errors);

        if (!errors.isEmpty()) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, values, errors, null, false);
            return;
        }

        try {
            managementService.update(bienId, new BienUpdateRequest(
                    validRue, validVille, validQuartier, validCodePostal,
                    surface, nbPieces, loyerBase, charges, expectedVersion
            ));
            FlashMessages.success(request, "property.flash.updated", null);
            response.sendRedirect(request.getContextPath() + "/gestion/biens/" + bienId);
        } catch (OptimisticLockException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_CONFLICT, null, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, values, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleArchive(HttpServletRequest request, HttpServletResponse response, long bienId)
            throws ServletException, IOException {
        Map<String, String> errors = new LinkedHashMap<>();
        Integer expectedVersion = FormInputs.integer(
                "expectedVersion", request.getParameter("expectedVersion"),
                true, 0, Integer.MAX_VALUE, errors
        );
        if (!errors.isEmpty() || expectedVersion == null) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, null, false);
            return;
        }

        try {
            managementService.archive(bienId, expectedVersion);
            FlashMessages.success(request, "property.flash.archived", null);
            response.sendRedirect(request.getContextPath() + "/gestion/biens/" + bienId);
        } catch (OptimisticLockException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_CONFLICT, null, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleAssign(HttpServletRequest request, HttpServletResponse response, long bienId)
            throws ServletException, IOException {
        Map<String, String> errors = new LinkedHashMap<>();
        Long candidatureId = FormInputs.longId("assignCandidatureId", request.getParameter("candidatureId"), true, errors);
        Integer expectedVersion = FormInputs.integer(
                "expectedVersion", request.getParameter("expectedVersion"),
                true, 0, Integer.MAX_VALUE, errors
        );
        if (!errors.isEmpty() || candidatureId == null || expectedVersion == null) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, null, false);
            return;
        }

        try {
            AssignmentDto dto = assignmentService.assign(bienId, candidatureId, expectedVersion);
            request.getSession(true).setAttribute(SESSION_LAST_ASSIGNMENT, dto);
            FlashMessages.success(request, "property.flash.assigned", null);
            response.sendRedirect(request.getContextPath() + "/gestion/biens/" + bienId);
        } catch (OptimisticLockException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_CONFLICT, null, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleLeaseDraft(HttpServletRequest request, HttpServletResponse response, long bienId)
            throws ServletException, IOException {
        Map<String, String> errors = new LinkedHashMap<>();
        Long candidatureId = FormInputs.longId("leaseCandidatureId", request.getParameter("candidatureId"), true, errors);
        Integer expectedVersion = FormInputs.integer(
                "expectedVersion", request.getParameter("expectedVersion"),
                true, 0, Integer.MAX_VALUE, errors
        );
        String reference = FormInputs.requiredText("leaseReference", request.getParameter("reference"), 50, errors);
        var dateDebut = FormInputs.localDate("leaseDateDebut", request.getParameter("dateDebut"), true, errors);
        var dateFin = FormInputs.localDate("leaseDateFin", request.getParameter("dateFin"), true, errors);
        if (dateDebut != null && dateFin != null && !dateFin.isAfter(dateDebut)) {
            errors.put("leaseDateFin", "lease.error.dates");
        }
        BigDecimal depot = FormInputs.decimal("depotGarantie", request.getParameter("depotGarantie"), true, false, 10, errors);
        BigDecimal indexPercent = parseRevisionPercent(request.getParameter("indiceRevisionPercent"), errors);

        if (!errors.isEmpty()) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, null, false);
            return;
        }

        try {
            LeaseDto lease = leaseDraftService.create(new LeaseDraftRequest(
                    bienId, candidatureId, expectedVersion, reference,
                    dateDebut, dateFin, depot, indexPercent
            ));
            FlashMessages.success(request, "lease.flash.created", lease.reference());
            response.sendRedirect(request.getContextPath() + "/gestion/baux/" + lease.id());
        } catch (OptimisticLockException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_CONFLICT, null, Map.of(), null, true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardDetailWithError(request, response, bienId, HttpServletResponse.SC_BAD_REQUEST, null, errors, ex.getMessage(), false);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static BigDecimal parseRevisionPercent(String raw, Map<String, String> errors) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            errors.put("indiceRevisionPercent", "form.error.required");
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(trimmed);
            if (val.signum() < 0 || val.compareTo(new BigDecimal("100")) > 0 || val.scale() > 3) {
                errors.put("indiceRevisionPercent", "lease.error.revision_percent");
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            errors.put("indiceRevisionPercent", "form.error.invalid_number");
            return null;
        }
    }

    private void forwardCreateError(HttpServletRequest request, HttpServletResponse response,
                                    Map<String, String> values, Map<String, String> errors,
                                    String errorDetail) throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (errorDetail != null && !errorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        loadCreateReferenceData(request);
        request.getRequestDispatcher(VIEW_NEW).forward(request, response);
    }

    private void forwardDetailWithError(HttpServletRequest request, HttpServletResponse response,
                                        long bienId, int status,
                                        Map<String, String> submittedValues,
                                        Map<String, String> errors,
                                        String errorDetail, boolean conflict)
            throws ServletException, IOException {
        BienDetailsDto fresh;
        try {
            fresh = managementService.get(bienId);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(status);
        request.setAttribute("bien", fresh);
        loadDetailChoices(request, fresh);
        request.setAttribute("formValues", submittedValues != null ? submittedValues : toUpdateValues(fresh));
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasConflictError", conflict);
        request.setAttribute("hasValidationError", !conflict);
        if (errorDetail != null && !errorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_DETAIL).forward(request, response);
    }

    private void loadCreateReferenceData(HttpServletRequest request) {
        List<PropertyTypeDto> types = propertyTypeCache == null ? List.of() : propertyTypeCache.list();
        request.setAttribute("propertyTypes", types);
        if (references != null) {
            request.setAttribute("residences", references.residences());
            request.setAttribute("mandates", references.mandates());
            request.setAttribute("ownerAccounts", references.unlinkedOwnerAccounts());
        }
        if (ownerMandateService != null) {
            OwnerPageDto owners = ownerMandateService.listOwners(0, 100);
            request.setAttribute("owners", owners.items());
        } else {
            request.setAttribute("owners", List.of());
        }
    }

    private void loadDetailChoices(HttpServletRequest request, BienDetailsDto bien) {
        if (references == null) return;
        request.setAttribute("applicationChoices", references.applicationsForProperty(bien.id(),
                "RESERVE".equals(bien.statut()) ? "RETENUE" : "ELIGIBLE"));
    }

    private static Map<String, String> toUpdateValues(BienDetailsDto b) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("rue", FormInputs.safeEcho(b.rue()));
        map.put("ville", FormInputs.safeEcho(b.ville()));
        map.put("quartier", FormInputs.safeEcho(b.quartier()));
        map.put("codePostal", FormInputs.safeEcho(b.codePostal()));
        map.put("surface", b.surface() == null ? "" : b.surface().toPlainString());
        map.put("nbPieces", b.nbPieces() == null ? "" : String.valueOf(b.nbPieces()));
        map.put("loyerBase", b.loyerBase() == null ? "" : b.loyerBase().toPlainString());
        map.put("charges", b.charges() == null ? "0" : b.charges().toPlainString());
        map.put("expectedVersion", b.version() == null ? "0" : String.valueOf(b.version()));
        return map;
    }

    static Long parseSingleId(String pathInfo) {
        if (pathInfo == null || !pathInfo.matches("/\\d+")) {
            return null;
        }
        try {
            long id = Long.parseLong(pathInfo.substring(1));
            return id > 0 ? id : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static Long parseArchiveId(String pathInfo) {
        return parseSubActionId(pathInfo, "/archivage");
    }

    static Long parseSubActionId(String pathInfo, String suffix) {
        if (pathInfo == null || !pathInfo.matches("/\\d+" + java.util.regex.Pattern.quote(suffix))) {
            return null;
        }
        String num = pathInfo.substring(1, pathInfo.indexOf(suffix));
        try {
            long id = Long.parseLong(num);
            return id > 0 ? id : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
