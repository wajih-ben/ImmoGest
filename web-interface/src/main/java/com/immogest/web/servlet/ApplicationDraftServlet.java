package com.immogest.web.servlet;

import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.dto.BienSummaryDto;
import com.immogest.core.ejb.ApplicationDraftService;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.WebErrorSupport;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.ejb.EJB;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * F-07 / F-12 staged tenant application controller bound to one @Stateful ApplicationDraftService per session.
 * Route: /locataire/candidature
 */
@WebServlet("/locataire/candidature")
public class ApplicationDraftServlet extends HttpServlet {

    public static final String VIEW_APPLICATION = "/WEB-INF/jsp/locataire/candidature.jsp";
    public static final String SESSION_EJB_KEY = "immogest.ejb.applicationDraftService";
    public static final String SESSION_DTO_KEY = "immogest.application.currentDto";
    public static final String SESSION_GUARANTOR_NAME_KEY = "immogest.application.guarantorName";
    public static final String SESSION_GUARANTOR_INCOME_KEY = "immogest.application.guarantorIncome";
    public static final String SESSION_PROPERTY_KEY = "immogest.application.property";

    @EJB
    private BienSearchService propertySearch;

    private final Supplier<ApplicationDraftService> draftServiceLookup;

    public ApplicationDraftServlet() {
        this(ApplicationDraftServlet::defaultLookup);
    }

    public ApplicationDraftServlet(Supplier<ApplicationDraftService> draftServiceLookup) {
        this.draftServiceLookup = draftServiceLookup;
    }

    public ApplicationDraftServlet(Supplier<ApplicationDraftService> draftServiceLookup,
                                   BienSearchService propertySearch) {
        this.draftServiceLookup = draftServiceLookup;
        this.propertySearch = propertySearch;
    }

    private static ApplicationDraftService defaultLookup() {
        try {
            return (ApplicationDraftService) new InitialContext().lookup("java:module/ApplicationDraftService");
        } catch (NamingException ex) {
            throw new IllegalStateException("Cannot lookup ApplicationDraftService", ex);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        HttpSession session = request.getSession(false);
        ApplicationDto currentDto = session != null && session.getAttribute(SESSION_DTO_KEY) instanceof ApplicationDto dto
                ? dto : null;
        Map<String, String> values = new LinkedHashMap<>();
        String preBienId = FormInputs.trimToNull(request.getParameter("bienId"));
        if (preBienId != null) {
            values.put("bienId", preBienId);
        }
        if (session != null) {
            Object gName = session.getAttribute(SESSION_GUARANTOR_NAME_KEY);
            Object gIncome = session.getAttribute(SESSION_GUARANTOR_INCOME_KEY);
            if (gName instanceof String nameStr) {
                values.put("nomGarant", nameStr);
            }
            if (gIncome instanceof String incStr) {
                values.put("revenusGarant", incStr);
            }
        }
        request.setAttribute("applicationDto", currentDto);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", Map.of());
        bindSelectedProperty(request, session, preBienId != null ? preBienId
                : currentDto == null ? null : String.valueOf(currentDto.bienId()));
        request.getRequestDispatcher(VIEW_APPLICATION).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = FormInputs.trimToNull(request.getParameter("action"));
        if (action == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        switch (action) {
            case "start" -> handleStart(request, response);
            case "guarantor" -> handleGuarantor(request, response);
            case "submit" -> handleSubmit(request, response);
            case "reset" -> handleReset(request, response);
            default -> response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        }
    }

    private void handleStart(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String bienIdRaw = capture(values, "bienId", request.getParameter("bienId"));
        String incomeRaw = capture(values, "revenusFoyer", request.getParameter("revenusFoyer"));

        Long bienId = FormInputs.longId("bienId", bienIdRaw, true, errors);
        BigDecimal income = FormInputs.decimal("revenusFoyer", incomeRaw, true, true, 10, errors);

        if (!errors.isEmpty()) {
            forwardWithError(request, response, values, errors, null);
            return;
        }

        HttpSession session = request.getSession(true);
        ApplicationDraftService draft = getOrCreateDraftBean(session);
        try {
            ApplicationDto dto = draft.start(bienId, income);
            session.setAttribute(SESSION_DTO_KEY, dto);
            if (propertySearch != null) {
                propertySearch.findAvailable(bienId).ifPresent(bien -> session.setAttribute(SESSION_PROPERTY_KEY, bien));
            }
            session.removeAttribute(SESSION_GUARANTOR_NAME_KEY);
            session.removeAttribute(SESSION_GUARANTOR_INCOME_KEY);
            FlashMessages.success(request, "application.flash.started", null);
            response.sendRedirect(request.getContextPath() + "/locataire/candidature");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleGuarantor(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        boolean hasGuarantor = FormInputs.checkbox(request.getParameter("aGarant"));
        values.put("aGarant", String.valueOf(hasGuarantor));
        String nameRaw = capture(values, "nomGarant", request.getParameter("nomGarant"));
        String incomeRaw = capture(values, "revenusGarant", request.getParameter("revenusGarant"));

        String validName = null;
        BigDecimal validIncome = null;
        if (hasGuarantor) {
            validName = FormInputs.requiredText("nomGarant", nameRaw, 150, errors);
            validIncome = FormInputs.decimal("revenusGarant", incomeRaw, true, true, 10, errors);
        }

        if (!errors.isEmpty()) {
            forwardWithError(request, response, values, errors, null);
            return;
        }

        HttpSession session = request.getSession(true);
        ApplicationDraftService draft = getOrCreateDraftBean(session);
        try {
            ApplicationDto dto = draft.setGuarantor(hasGuarantor, validName, validIncome);
            session.setAttribute(SESSION_DTO_KEY, dto);
            if (hasGuarantor) {
                session.setAttribute(SESSION_GUARANTOR_NAME_KEY, validName);
                session.setAttribute(SESSION_GUARANTOR_INCOME_KEY, validIncome.toPlainString());
            } else {
                session.removeAttribute(SESSION_GUARANTOR_NAME_KEY);
                session.removeAttribute(SESSION_GUARANTOR_INCOME_KEY);
            }
            FlashMessages.success(request, "application.flash.guarantor_saved", null);
            response.sendRedirect(request.getContextPath() + "/locataire/candidature");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleSubmit(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(SESSION_EJB_KEY) instanceof ApplicationDraftService draft)) {
            forwardWithError(request, response, Map.of(), Map.of(), "No active draft in this session");
            return;
        }
        try {
            ApplicationDto submitted = draft.submit();
            session.setAttribute(SESSION_DTO_KEY, submitted);
            closeAndClearBean(session, draft);
            if ("BLOQUEE_SOLVABILITE".equals(submitted.statut())) {
                FlashMessages.error(request, "application.flash.blocked_solvency", null);
            } else {
                FlashMessages.success(request, "application.flash.submitted", null);
            }
            response.sendRedirect(request.getContextPath() + "/locataire/candidature");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, Map.of(), Map.of(), ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleReset(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            if (session.getAttribute(SESSION_EJB_KEY) instanceof ApplicationDraftService draft) {
                closeAndClearBean(session, draft);
            }
            session.removeAttribute(SESSION_DTO_KEY);
            session.removeAttribute(SESSION_GUARANTOR_NAME_KEY);
            session.removeAttribute(SESSION_GUARANTOR_INCOME_KEY);
            session.removeAttribute(SESSION_PROPERTY_KEY);
        }
        response.sendRedirect(request.getContextPath() + "/locataire/candidature");
    }

    private ApplicationDraftService getOrCreateDraftBean(HttpSession session) {
        Object existing = session.getAttribute(SESSION_EJB_KEY);
        if (existing instanceof ApplicationDraftService bean) {
            return bean;
        }
        ApplicationDraftService created = draftServiceLookup.get();
        session.setAttribute(SESSION_EJB_KEY, created);
        return created;
    }

    private static void closeAndClearBean(HttpSession session, ApplicationDraftService draft) {
        try {
            draft.close();
        } catch (RuntimeException ignored) {
            // Bean may already have timed out or been removed by the container.
        } finally {
            session.removeAttribute(SESSION_EJB_KEY);
        }
    }

    private void forwardWithError(HttpServletRequest request, HttpServletResponse response,
                                  Map<String, String> values, Map<String, String> errors,
                                  String errorDetail) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        ApplicationDto currentDto = session != null && session.getAttribute(SESSION_DTO_KEY) instanceof ApplicationDto dto
                ? dto : null;
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("applicationDto", currentDto);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        bindSelectedProperty(request, session, values.get("bienId") != null ? values.get("bienId")
                : currentDto == null ? null : String.valueOf(currentDto.bienId()));
        if (errorDetail != null && !errorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_APPLICATION).forward(request, response);
    }

    private void bindSelectedProperty(HttpServletRequest request, HttpSession session, String rawId) {
        if (rawId == null) return;
        try {
            long id = Long.parseLong(rawId);
            if (session != null && session.getAttribute(SESSION_PROPERTY_KEY) instanceof BienSummaryDto saved
                    && saved.id() == id) {
                request.setAttribute("selectedBien", saved);
            } else if (propertySearch != null) {
                propertySearch.findAvailable(id).ifPresent(bien -> request.setAttribute("selectedBien", bien));
            }
        } catch (NumberFormatException ignored) {
            // The form's existing validation handles invalid identifiers.
        }
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return raw;
    }
}
