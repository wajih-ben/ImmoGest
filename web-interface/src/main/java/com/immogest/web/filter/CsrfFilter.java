package com.immogest.web.filter;

import com.immogest.web.security.CsrfTokens;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Enforces CSRF token presence and validity on all state-changing HTTP requests (S-09).
 */
public class CsrfFilter implements Filter {

    public static final String VIEW_403 = "/WEB-INF/jsp/error/403.jsp";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (!(req instanceof HttpServletRequest httpReq) || !(res instanceof HttpServletResponse httpRes)) {
            chain.doFilter(req, res);
            return;
        }

        // Pas de session creee pour l'API ni les assets: le jeton CSRF ne sert
        // qu'aux formulaires de l'interface (authentification par cookie).
        if (!isApiRequest(httpReq) && !isAssetRequest(httpReq)) {
            CsrfTokens.bindToRequest(httpReq);
        }

        String method = httpReq.getMethod();
        if (method == null || SAFE_METHODS.contains(method.toUpperCase())) {
            chain.doFilter(req, res);
            return;
        }

        // Un appel API en Bearer n'est pas une authentification ambiante:
        // le navigateur ne joint pas l'en-tete tout seul, donc pas de CSRF
        // possible. Les appels API par cookie __session restent proteges.
        if (isApiRequest(httpReq) && hasBearerToken(httpReq)) {
            chain.doFilter(req, res);
            return;
        }

        if (isInternalRelayRequest(httpReq)) {
            chain.doFilter(req, res);
            return;
        }

        HttpSession session = httpReq.getSession(false);
        String candidate = extractCandidateToken(httpReq);
        if (!CsrfTokens.isValid(session, candidate)) {
            httpRes.setStatus(HttpServletResponse.SC_FORBIDDEN);
            httpReq.setAttribute("errorCode", 403);
            httpReq.setAttribute("csrfRejected", Boolean.TRUE);
            httpReq.getRequestDispatcher(VIEW_403).forward(httpReq, httpRes);
            return;
        }

        chain.doFilter(req, res);
    }

    private static String extractCandidateToken(HttpServletRequest request) {
        String header = request.getHeader(CsrfTokens.HEADER_NAME);
        if (header != null && !header.isBlank()) {
            return header;
        }
        String param = request.getParameter(CsrfTokens.PARAM_NAME);
        if (param != null && !param.isBlank()) {
            return param;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase().startsWith("multipart/form-data")) {
            try {
                Part part = request.getPart(CsrfTokens.PARAM_NAME);
                if (part != null && part.getSize() <= 256) {
                    try (InputStream in = part.getInputStream()) {
                        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    }
                }
            } catch (IOException | ServletException ignored) {
                return null;
            }
        }
        return null;
    }

    private static String pathOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        return (ctx != null && !ctx.isEmpty() && uri != null && uri.startsWith(ctx))
                ? uri.substring(ctx.length())
                : uri;
    }

    private static boolean isApiRequest(HttpServletRequest request) {
        String path = pathOf(request);
        return path != null && (path.equals("/api") || path.startsWith("/api/"));
    }

    private static boolean isAssetRequest(HttpServletRequest request) {
        String path = pathOf(request);
        return path != null && path.startsWith("/assets/");
    }

    private static boolean hasBearerToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        return auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)
                && !auth.substring(7).isBlank();
    }

    private static boolean isInternalRelayRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        String path = (ctx != null && !ctx.isEmpty() && uri != null && uri.startsWith(ctx))
                ? uri.substring(ctx.length())
                : uri;
        return "/admin/notifications/relay".equals(path)
                && com.immogest.web.servlet.NotificationRelayServlet.hasValidRelayKey(request);
    }
}
