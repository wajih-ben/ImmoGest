package com.immogest.web.servlet;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.ai.NaturalLanguageSearchAiService;
import com.immogest.web.ai.NaturalLanguageSearchAiService.ParsedSearchFilters;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-05 public property search controller (GET /biens).
 * Consumes BienSearchService.searchAvailable and renders only BienSummaryDto fields.
 */
@WebServlet("/biens")
public class BienSearchServlet extends HttpServlet {

    public static final String VIEW_LIST = "/WEB-INF/jsp/biens/list.jsp";
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_TEXT_LENGTH = 100;

    @EJB
    private BienSearchService searchService;

    private final NaturalLanguageSearchAiService nlSearchService;

    public BienSearchServlet() {
        this.nlSearchService = new NaturalLanguageSearchAiService();
    }

    public BienSearchServlet(BienSearchService searchService) {
        this(searchService, new NaturalLanguageSearchAiService());
    }

    public BienSearchServlet(BienSearchService searchService, NaturalLanguageSearchAiService nlSearchService) {
        this.searchService = searchService;
        this.nlSearchService = nlSearchService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);

        if ("admin_restricted".equals(request.getParameter("error"))) {
            String roleName = request.getParameter("role") != null ? request.getParameter("role") : "Administrateur";
            request.setAttribute(FlashMessages.REQUEST_ATTR, new FlashMessages.Flash("error", null, "Accès refusé : En tant que " + roleName + ", vous ne pouvez pas postuler à un bien ou accéder à la gestion locative. Veuillez vous connecter avec un compte Locataire ou Gestionnaire."));
        }

        String aiQuery = trimToNull(request.getParameter("q"));
        String ville = trimToNull(request.getParameter("ville"));
        String quartier = trimToNull(request.getParameter("quartier"));
        String type = trimToNull(request.getParameter("type"));
        String surfaceMinRaw = trimToNull(request.getParameter("surfaceMin"));
        String surfaceMaxRaw = trimToNull(request.getParameter("surfaceMax"));
        String loyerMinRaw = trimToNull(request.getParameter("loyerMin"));
        String loyerMaxRaw = trimToNull(request.getParameter("loyerMax"));
        String pageRaw = trimToNull(request.getParameter("page"));
        String pageSizeRaw = trimToNull(request.getParameter("pageSize"));

        if (aiQuery != null && nlSearchService != null) {
            ParsedSearchFilters parsed = nlSearchService.parse(aiQuery);
            if (ville == null) ville = parsed.ville();
            if (quartier == null) quartier = parsed.quartier();
            if (type == null) type = parsed.codeType();
            if (surfaceMinRaw == null && parsed.surfaceMin() != null) surfaceMinRaw = parsed.surfaceMin().toPlainString();
            if (surfaceMaxRaw == null && parsed.surfaceMax() != null) surfaceMaxRaw = parsed.surfaceMax().toPlainString();
            if (loyerMinRaw == null && parsed.loyerMin() != null) loyerMinRaw = parsed.loyerMin().toPlainString();
            if (loyerMaxRaw == null && parsed.loyerMax() != null) loyerMaxRaw = parsed.loyerMax().toPlainString();
            request.setAttribute("aiQuery", aiQuery);
            request.setAttribute("aiSource", parsed.source());
        }

        Map<String, String> formValues = new LinkedHashMap<>();
        formValues.put("ville", safeEcho(ville));
        formValues.put("quartier", safeEcho(quartier));
        formValues.put("type", safeEcho(type));
        formValues.put("surfaceMin", safeEcho(surfaceMinRaw));
        formValues.put("surfaceMax", safeEcho(surfaceMaxRaw));
        formValues.put("loyerMin", safeEcho(loyerMinRaw));
        formValues.put("loyerMax", safeEcho(loyerMaxRaw));
        formValues.put("pageSize", pageSizeRaw == null ? String.valueOf(DEFAULT_PAGE_SIZE) : pageSizeRaw);

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        validateTextLength("ville", ville, fieldErrors);
        validateTextLength("quartier", quartier, fieldErrors);
        validateTextLength("type", type, fieldErrors);

        BigDecimal surfaceMin = parsePositiveOrZeroDecimal("surfaceMin", surfaceMinRaw, fieldErrors);
        BigDecimal surfaceMax = parsePositiveOrZeroDecimal("surfaceMax", surfaceMaxRaw, fieldErrors);
        BigDecimal loyerMin = parsePositiveOrZeroDecimal("loyerMin", loyerMinRaw, fieldErrors);
        BigDecimal loyerMax = parsePositiveOrZeroDecimal("loyerMax", loyerMaxRaw, fieldErrors);

        if (surfaceMin != null && surfaceMax != null && surfaceMin.compareTo(surfaceMax) > 0) {
            fieldErrors.put("surfaceMax", "biens.error.range_surface");
        }
        if (loyerMin != null && loyerMax != null && loyerMin.compareTo(loyerMax) > 0) {
            fieldErrors.put("loyerMax", "biens.error.range_loyer");
        }

        int pageSize = parseInt("pageSize", pageSizeRaw, DEFAULT_PAGE_SIZE, 1, MAX_PAGE_SIZE, fieldErrors);
        int maxPage = Integer.MAX_VALUE / Math.max(1, pageSize); // Ensure pageSize is at least 1 to prevent division by zero
        int page = parseInt("page", pageRaw, DEFAULT_PAGE, 0, maxPage, fieldErrors);

        request.setAttribute("filters", formValues);
        request.setAttribute("fieldErrors", fieldErrors);
        request.setAttribute("paginationBaseUrl", buildPaginationBaseUrl(request.getContextPath(), formValues));

        if (!fieldErrors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("searchResult", new BienSearchResultDto(List.of(), 0L, DEFAULT_PAGE, DEFAULT_PAGE_SIZE));
            request.setAttribute("hasValidationError", Boolean.TRUE);
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_LIST);
            return;
        }

        try {
            BienSearchRequest searchRequest = new BienSearchRequest(
                    ville, quartier, type,
                    surfaceMin, surfaceMax,
                    loyerMin, loyerMax,
                    page, pageSize
            );
            BienSearchResultDto result = com.immogest.web.support.RequestPerformance.measure("catalog-sql", () -> searchService.searchAvailable(searchRequest));
            request.setAttribute("searchResult", result);
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_LIST);
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("searchResult", new BienSearchResultDto(List.of(), 0L, DEFAULT_PAGE, DEFAULT_PAGE_SIZE));
            request.setAttribute("hasValidationError", Boolean.TRUE);
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_LIST);
        } catch (RuntimeException exception) {
            WebErrorSupport.handle(request, response, exception);
        }
    }

    static String buildPaginationBaseUrl(String contextPath, Map<String, String> filters) {
        String prefix = (contextPath == null ? "" : contextPath) + "/biens";
        StringBuilder sb = new StringBuilder(prefix);
        boolean first = true;
        for (String key : List.of("ville", "quartier", "type", "surfaceMin", "surfaceMax", "loyerMin", "loyerMax")) {
            String value = filters.get(key);
            if (value != null && !value.isBlank()) {
                sb.append(first ? '?' : '&');
                first = false;
                sb.append(key).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }
        return sb.toString();
    }

    private static void validateTextLength(String field, String value, Map<String, String> errors) {
        if (value != null && value.length() > MAX_TEXT_LENGTH) {
            errors.put(field, "biens.error.text_length");
        }
    }

    private static BigDecimal parsePositiveOrZeroDecimal(String field, String raw, Map<String, String> errors) {
        if (raw == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw);
            if (value.signum() < 0) {
                errors.put(field, "biens.error.non_negative");
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.put(field, "biens.error.invalid_number");
            return null;
        }
    }

    private static int parseInt(String field, String raw, int defaultValue, int min, int max, Map<String, String> errors) {
        if (raw == null) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(raw);
            if (parsed < min || parsed > max) {
                errors.put(field, "biens.error.invalid_pagination");
                return defaultValue;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.put(field, "biens.error.invalid_pagination");
            return defaultValue;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String safeEcho(String value) {
        return value == null ? "" : value;
    }
}
