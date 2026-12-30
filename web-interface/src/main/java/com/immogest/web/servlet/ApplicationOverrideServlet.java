package com.immogest.web.servlet;

import com.immogest.core.dto.ApplicationDto;
import com.immogest.core.ejb.ApplicationOverrideService;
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
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * RM-02 manager solvency override controller.
 * Route: /gestion/candidatures/forcage
 */
@WebServlet("/gestion/candidatures/forcage")
public class ApplicationOverrideServlet extends HttpServlet {

    public static final String VIEW_OVERRIDE = "/WEB-INF/jsp/gestion/candidature-forcage.jsp";
    public static final String SESSION_LAST_OVERRIDE_KEY = "immogest.override.lastDto";

    @EJB
    private ApplicationOverrideService overrideService;

    @EJB
    private UiReferenceService references;

    public ApplicationOverrideServlet() {
    }

    public ApplicationOverrideServlet(ApplicationOverrideService overrideService) {
        this.overrideService = overrideService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(SESSION_LAST_OVERRIDE_KEY) instanceof ApplicationDto dto) {
            request.setAttribute("forcedDto", dto);
            session.removeAttribute(SESSION_LAST_OVERRIDE_KEY);
        }
        request.setAttribute("formValues", Map.of());
        request.setAttribute("fieldErrors", Map.of());
        loadChoices(request);
        request.getRequestDispatcher(VIEW_OVERRIDE).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String idRaw = request.getParameter("candidatureId");
        String justificationRaw = request.getParameter("justification");
        values.put("candidatureId", idRaw == null ? "" : idRaw.trim());
        values.put("justification", justificationRaw == null ? "" : justificationRaw.trim());

        Long candidatureId = FormInputs.longId("candidatureId", idRaw, true, errors);
        String justification = FormInputs.requiredText("justification", justificationRaw, 2000, errors);

        if (!errors.isEmpty()) {
            forwardWithError(request, response, values, errors, null);
            return;
        }

        try {
            ApplicationDto forced = overrideService.force(candidatureId, justification);
            request.getSession(true).setAttribute(SESSION_LAST_OVERRIDE_KEY, forced);
            FlashMessages.success(request, "override.flash.forced", null);
            response.sendRedirect(request.getContextPath() + "/gestion/candidatures/forcage");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void forwardWithError(HttpServletRequest request, HttpServletResponse response,
                                  Map<String, String> values, Map<String, String> errors,
                                  String errorDetail) throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        loadChoices(request);
        if (errorDetail != null && !errorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_OVERRIDE).forward(request, response);
    }

    private void loadChoices(HttpServletRequest request) {
        if (references != null) request.setAttribute("blockedApplications", references.blockedApplications());
    }
}
