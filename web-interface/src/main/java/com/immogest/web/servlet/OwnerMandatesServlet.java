package com.immogest.web.servlet;

import com.immogest.core.dto.MandateTermsRequest;
import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.OwnerMandateDetailsDto;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-02 owner mandates viewer, mandate addition, and owner/mandate edit controller.
 * Route pattern: /gestion/proprietaires/{ownerId}/mandats and /gestion/proprietaires/{ownerId}/mandats/{mandateId}
 */
@WebServlet("/gestion/proprietaires/*")
public class OwnerMandatesServlet extends HttpServlet {

    public static final String VIEW_MANDATES = "/WEB-INF/jsp/gestion/owner-mandates.jsp";
    public static final String VIEW_MANDATE_EDIT = "/WEB-INF/jsp/gestion/owner-mandate-edit.jsp";
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    @EJB
    private OwnerMandateService ownerMandateService;

    public OwnerMandatesServlet() {
    }

    public OwnerMandatesServlet(OwnerMandateService ownerMandateService) {
        this.ownerMandateService = ownerMandateService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        ParsedPath path = parsePath(request.getPathInfo());
        if (path == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try {
            if (path.mandateId() == null) {
                List<OwnerMandateDetailsDto> mandates = ownerMandateService.list(path.ownerId());
                request.setAttribute("ownerId", path.ownerId());
                request.setAttribute("mandates", mandates);
                request.setAttribute("formValues", Map.of());
                request.setAttribute("fieldErrors", Map.of());
                request.getRequestDispatcher(VIEW_MANDATES).forward(request, response);
                return;
            }

            OwnerMandateDetailsDto details = ownerMandateService.get(path.ownerId(), path.mandateId());
            request.setAttribute("details", details);
            request.setAttribute("formValues", toValuesMap(details));
            request.setAttribute("fieldErrors", Map.of());
            request.getRequestDispatcher(VIEW_MANDATE_EDIT).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ParsedPath path = parsePath(request.getPathInfo());
        if (path == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        if (path.mandateId() == null) {
            handleCreateMandate(request, response, path.ownerId());
            return;
        }
        handleUpdateOwnerAndMandate(request, response, path.ownerId(), path.mandateId());
    }

    private void handleCreateMandate(HttpServletRequest request, HttpServletResponse response, long ownerId)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String reference = PropertyAndOwnerFormParser.capture(values, "reference", request.getParameter("reference"));
        String rateRaw = PropertyAndOwnerFormParser.capture(values, "tauxHonoraires", request.getParameter("tauxHonoraires"));
        String startRaw = PropertyAndOwnerFormParser.capture(values, "dateDebut", request.getParameter("dateDebut"));
        String endRaw = PropertyAndOwnerFormParser.capture(values, "dateFin", request.getParameter("dateFin"));

        String validRef = FormInputs.requiredText("reference", reference, 50, errors);
        BigDecimal rate = FormInputs.decimal("tauxHonoraires", rateRaw, true, false, 3, errors);
        if (rate != null && rate.compareTo(HUNDRED) > 0) {
            errors.put("tauxHonoraires", "owner.error.fee_range");
        }
        LocalDate start = FormInputs.localDate("dateDebut", startRaw, true, errors);
        LocalDate end = FormInputs.localDate("dateFin", endRaw, true, errors);
        if (start != null && end != null && end.isBefore(start)) {
            errors.put("dateFin", "owner.error.mandate_dates");
        }

        if (!errors.isEmpty()) {
            forwardMandateListWithErrors(request, response, ownerId, values, errors, null);
            return;
        }

        try {
            OwnerMandateDetailsDto created = ownerMandateService.createMandate(
                    ownerId,
                    new MandateTermsRequest(validRef, rate, start, end)
            );
            FlashMessages.success(request, "mandate.flash.created", created.mandatReference());
            response.sendRedirect(request.getContextPath() + "/gestion/proprietaires/" + ownerId + "/mandats");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardMandateListWithErrors(request, response, ownerId, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleUpdateOwnerAndMandate(HttpServletRequest request, HttpServletResponse response,
                                             long ownerId, long mandateId) throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();
        OwnerMandateCreateRequest reqDto = PropertyAndOwnerFormParser.parseOwnerMandate(request, values, errors);

        if (!errors.isEmpty() || reqDto == null) {
            forwardMandateEditWithErrors(request, response, ownerId, mandateId, values, errors, null);
            return;
        }

        try {
            OwnerMandateDetailsDto updated = ownerMandateService.update(ownerId, mandateId, reqDto);
            FlashMessages.success(request, "mandate.flash.updated", updated.mandatReference());
            response.sendRedirect(request.getContextPath()
                    + "/gestion/proprietaires/" + ownerId + "/mandats/" + mandateId);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardMandateEditWithErrors(request, response, ownerId, mandateId, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void forwardMandateListWithErrors(HttpServletRequest request, HttpServletResponse response,
                                              long ownerId, Map<String, String> values,
                                              Map<String, String> errors, String errorDetail)
            throws ServletException, IOException {
        try {
            request.setAttribute("mandates", ownerMandateService.list(ownerId));
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("ownerId", ownerId);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (errorDetail != null) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_MANDATES).forward(request, response);
    }

    private void forwardMandateEditWithErrors(HttpServletRequest request, HttpServletResponse response,
                                              long ownerId, long mandateId, Map<String, String> values,
                                              Map<String, String> errors, String errorDetail)
            throws ServletException, IOException {
        try {
            request.setAttribute("details", ownerMandateService.get(ownerId, mandateId));
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (errorDetail != null) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_MANDATE_EDIT).forward(request, response);
    }

    private static Map<String, String> toValuesMap(OwnerMandateDetailsDto d) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("nom", FormInputs.safeEcho(d.nom()));
        map.put("prenom", FormInputs.safeEcho(d.prenom()));
        map.put("email", FormInputs.safeEcho(d.email()));
        map.put("telephone", FormInputs.safeEcho(d.telephone()));
        map.put("iban", FormInputs.safeEcho(d.iban()));
        map.put("adresse", FormInputs.safeEcho(d.adresse()));
        map.put("mandatReference", FormInputs.safeEcho(d.mandatReference()));
        map.put("tauxHonoraires", d.tauxHonoraires() == null ? "" : d.tauxHonoraires().toPlainString());
        map.put("dateDebut", d.dateDebut() == null ? "" : d.dateDebut().toString());
        map.put("dateFin", d.dateFin() == null ? "" : d.dateFin().toString());
        return map;
    }

    record ParsedPath(long ownerId, Long mandateId) {
    }

    static ParsedPath parsePath(String pathInfo) {
        if (pathInfo == null || pathInfo.isBlank()) {
            return null;
        }
        String[] segments = pathInfo.replaceAll("^/+|/+$", "").split("/");
        if (segments.length == 2 && "mandats".equals(segments[1])) {
            Long ownerId = parsePositiveId(segments[0]);
            return ownerId == null ? null : new ParsedPath(ownerId, null);
        }
        if (segments.length == 3 && "mandats".equals(segments[1])) {
            Long ownerId = parsePositiveId(segments[0]);
            Long mandateId = parsePositiveId(segments[2]);
            return ownerId != null && mandateId != null ? new ParsedPath(ownerId, mandateId) : null;
        }
        return null;
    }

    private static Long parsePositiveId(String raw) {
        try {
            long val = Long.parseLong(raw);
            return val > 0 ? val : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
