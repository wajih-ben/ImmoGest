package com.immogest.web.servlet;

import com.immogest.core.dto.BienCreateRequest;
import com.immogest.core.dto.OwnerMandateCreateRequest;
import com.immogest.core.dto.OwnerPageDto;
import com.immogest.core.dto.OwnerPortfolioCreateRequest;
import com.immogest.core.dto.OwnerPortfolioCreatedDto;
import com.immogest.core.dto.PropertyTypeDto;
import com.immogest.core.ejb.OwnerMandateService;
import com.immogest.core.ejb.PropertyTypeCache;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-02 & F-01 atomic owner/mandate/first-property controller and manager owner listing.
 * Routes: GET /gestion/proprietaires, GET/POST /gestion/proprietaires/nouveau
 */
@WebServlet(urlPatterns = {"/gestion/proprietaires", "/gestion/proprietaires/nouveau"})
public class OwnerPortfolioServlet extends HttpServlet {

    public static final String VIEW_LIST = "/WEB-INF/jsp/gestion/owners-list.jsp";
    public static final String VIEW_NEW = "/WEB-INF/jsp/gestion/owner-new.jsp";
    private static final int DEFAULT_PAGE_SIZE = 20;

    @EJB
    private OwnerMandateService ownerMandateService;

    @EJB
    private PropertyTypeCache propertyTypeCache;

    @EJB
    private UiReferenceService references;

    public OwnerPortfolioServlet() {
    }

    public OwnerPortfolioServlet(OwnerMandateService ownerMandateService, PropertyTypeCache propertyTypeCache) {
        this.ownerMandateService = ownerMandateService;
        this.propertyTypeCache = propertyTypeCache;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        if ("/gestion/proprietaires/nouveau".equals(request.getServletPath())) {
            Map<String, String> values = new LinkedHashMap<>();
            values.put("type", "APPARTEMENT");
            values.put("charges", "0");
            request.setAttribute("formValues", values);
            request.setAttribute("fieldErrors", Map.of());
            loadPropertyTypes(request);
            request.getRequestDispatcher(VIEW_NEW).forward(request, response);
            return;
        }

        Map<String, String> errors = new LinkedHashMap<>();
        Integer page = FormInputs.integer("page", request.getParameter("page"), false, 0, Integer.MAX_VALUE, errors);
        Integer pageSize = FormInputs.integer("pageSize", request.getParameter("pageSize"), false, 1, 100, errors);
        int effectivePage = page == null ? 0 : page;
        int effectiveSize = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;

        try {
            OwnerPageDto result = ownerMandateService.listOwners(effectivePage, effectiveSize);
            request.setAttribute("ownerPage", result);
            request.getRequestDispatcher(VIEW_LIST).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!"/gestion/proprietaires/nouveau".equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        OwnerMandateCreateRequest ownerReq = PropertyAndOwnerFormParser.parseOwnerMandate(request, values, errors);
        BienCreateRequest propertyReq = PropertyAndOwnerFormParser.parsePropertyCreate(request, true, values, errors);

        if (!errors.isEmpty() || ownerReq == null || propertyReq == null) {
            forwardInvalidForm(request, response, values, errors, null);
            return;
        }

        try {
            OwnerPortfolioCreatedDto created = ownerMandateService.createOwnerWithFirstProperty(
                    new OwnerPortfolioCreateRequest(ownerReq, propertyReq)
            );
            FlashMessages.success(
                    request,
                    "owner.flash.created",
                    null
            );
            response.sendRedirect(request.getContextPath() + "/gestion/biens/" + created.bienId());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardInvalidForm(request, response, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void forwardInvalidForm(HttpServletRequest request, HttpServletResponse response,
                                    Map<String, String> values, Map<String, String> errors,
                                    String formErrorDetail) throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (formErrorDetail != null && !formErrorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", formErrorDetail);
        }
        loadPropertyTypes(request);
        request.getRequestDispatcher(VIEW_NEW).forward(request, response);
    }

    private void loadPropertyTypes(HttpServletRequest request) {
        List<PropertyTypeDto> types = propertyTypeCache == null ? List.of() : propertyTypeCache.list();
        request.setAttribute("propertyTypes", types);
        if (references != null) request.setAttribute("residences", references.residences());
    }
}
