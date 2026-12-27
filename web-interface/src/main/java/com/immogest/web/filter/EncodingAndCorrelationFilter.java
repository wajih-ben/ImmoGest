package com.immogest.web.filter;

import com.immogest.core.audit.AuditRequestContext;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.UUID;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

/**
 * Filter 1: Enforces UTF-8 encoding and propagates X-Correlation-Id across the request lifecycle.
 */
public class EncodingAndCorrelationFilter implements Filter {

    private static final Logger log = Logger.getLogger(EncodingAndCorrelationFilter.class);
    public static final String HEADER_CORRELATION_ID = "X-Correlation-Id";
    public static final String ATTR_CORRELATION_ID = "correlationId";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());

        if (req instanceof HttpServletRequest httpReq && res instanceof HttpServletResponse httpRes) {
            String correlationId = sanitizeCorrelationId(httpReq.getHeader(HEADER_CORRELATION_ID));
            if (correlationId == null) {
                correlationId = UUID.randomUUID().toString();
            }
            httpReq.setAttribute(ATTR_CORRELATION_ID, correlationId);
            httpRes.setHeader(HEADER_CORRELATION_ID, correlationId);

            ensureCurrentUserAttribute(httpReq);
            // RM-08 : IP reelle pour l'audit EJB. getRemoteAddr seulement :
            // X-Forwarded-For est falsifiable, la gateway ne le croit pas non plus.
            AuditRequestContext.setClientIp(httpReq.getRemoteAddr());
            MDC.put("correlationId", correlationId);
        }

        com.immogest.web.support.RequestPerformance.start();
        long start = System.nanoTime();
        try {
            chain.doFilter(req, res);
        } finally {
            if (req instanceof HttpServletRequest httpReq && res instanceof HttpServletResponse httpRes) {
                long durationMs = (System.nanoTime() - start) / 1_000_000;
                log.infof("http_request method=%s path=%s status=%d durationMs=%d",
                        httpReq.getMethod(), httpReq.getRequestURI(), httpRes.getStatus(), durationMs);
            }
            com.immogest.web.support.RequestPerformance.finish(req instanceof HttpServletRequest http ? http.getServletPath() : "");
            MDC.remove("correlationId");
            AuditRequestContext.clear();
        }
    }

    static String sanitizeCorrelationId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 64 || !trimmed.matches("[A-Za-z0-9._-]+")) {
            return null;
        }
        return trimmed;
    }

    private static void ensureCurrentUserAttribute(HttpServletRequest request) {
        if (request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER) instanceof CurrentUserView) {
            return;
        }
        Principal principal = request.getUserPrincipal();
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            request.setAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER,
                    CurrentUserView.anonymous());
            return;
        }
        String resolvedRole = Role.ALL.stream()
                .filter(request::isUserInRole)
                .findFirst()
                .orElse(Role.LOCATAIRE);
        request.setAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER,
                new CurrentUserView(true, principal.getName(), resolvedRole, principal.getName(), null));
    }
}
