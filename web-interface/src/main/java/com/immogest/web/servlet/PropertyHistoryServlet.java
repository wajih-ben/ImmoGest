package com.immogest.web.servlet;

import com.immogest.core.dto.PropertyHistoryEntryDto;
import com.immogest.core.ejb.PropertyHistoryService;
import com.immogest.web.filter.EncodingAndCorrelationFilter;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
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
import jakarta.ws.rs.ServiceUnavailableException;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-03 property history controller.
 * Displays core E1 history ("baux et etats des lieux") and optionally aggregates E3 services.
 * Route: GET /gestion/historique?bienId=...
 */
@WebServlet("/gestion/historique")
public class PropertyHistoryServlet extends HttpServlet {

    public static final String VIEW_HISTORY = "/WEB-INF/jsp/gestion/property-history.jsp";
    private static final int DEFAULT_LIMIT = 20;

    @EJB
    private PropertyHistoryService historyService;

    @EJB
    private UiReferenceService references;

    public PropertyHistoryServlet() {
    }

    public PropertyHistoryServlet(PropertyHistoryService historyService) {
        this.historyService = historyService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);

        Map<String, String> errors = new LinkedHashMap<>();
        Long bienId = FormInputs.longId("bienId", request.getParameter("bienId"), true, errors);
        Integer limit = FormInputs.integer("limit", request.getParameter("limit"), false, 1, 100, errors);
        int effectiveLimit = limit == null ? DEFAULT_LIMIT : limit;
        boolean includeE3 = FormInputs.checkbox(request.getParameter("includeE3"));

        if (!errors.isEmpty() || bienId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("fieldErrors", errors);
            request.setAttribute("hasValidationError", Boolean.TRUE);
            request.setAttribute("entries", List.of());
            request.setAttribute("limit", effectiveLimit);
            request.setAttribute("includeE3", includeE3);
            request.getRequestDispatcher(VIEW_HISTORY).forward(request, response);
            return;
        }

        request.setAttribute("bienId", bienId);
        if (references != null) request.setAttribute("propertyLabel", references.propertyLabel(bienId));
        request.setAttribute("limit", effectiveLimit);
        request.setAttribute("includeE3", includeE3);
        request.setAttribute("fieldErrors", Map.of());

        try {
            if (includeE3) {
                String jwt = extractJwt(request);
                String correlationId = String.valueOf(request.getAttribute(EncodingAndCorrelationFilter.ATTR_CORRELATION_ID));
                if (jwt != null) {
                    try {
                        List<PropertyHistoryEntryDto> full = historyService.recentHistory(
                                bienId, effectiveLimit, jwt, correlationId
                        );
                        request.setAttribute("entries", full);
                        request.setAttribute("historyScope", "FULL_E3");
                        request.getRequestDispatcher(VIEW_HISTORY).forward(request, response);
                        return;
                    } catch (ServiceUnavailableException ex) {
                        request.setAttribute("e3Unavailable", Boolean.TRUE);
                    }
                } else {
                    request.setAttribute("e3TokenMissing", Boolean.TRUE);
                }
            }

            List<PropertyHistoryEntryDto> core = historyService.coreHistory(bienId);
            request.setAttribute("entries", core);
            request.setAttribute("historyScope", "CORE_ONLY");
            request.getRequestDispatcher(VIEW_HISTORY).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static String extractJwt(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = authHeader.substring(7).trim();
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
}
