package com.immogest.web.filter;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Logger;

/**
 * Filter 3: Structured HTTP access logging with correlation ID, status, latency, and subject.
 */
public class RequestLoggingFilter implements Filter {

    private static final Logger LOGGER = Logger.getLogger(RequestLoggingFilter.class.getName());

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (!(req instanceof HttpServletRequest httpReq) || !(res instanceof HttpServletResponse httpRes)) {
            chain.doFilter(req, res);
            return;
        }

        long startNanos = System.nanoTime();
        try {
            chain.doFilter(req, res);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            String correlationId = String.valueOf(httpReq.getAttribute(EncodingAndCorrelationFilter.ATTR_CORRELATION_ID));
            String subject = resolveSubject(httpReq);
            int status = httpRes.getStatus();
            LOGGER.info(() -> String.format("HTTP %s %s status=%d durationMs=%d correlationId=%s user=%s",
                    httpReq.getMethod(),
                    httpReq.getRequestURI(),
                    status,
                    durationMs,
                    correlationId,
                    subject));
        }
    }

    private static String resolveSubject(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (attr instanceof CurrentUserView view && view.authenticated()) {
            return view.subject();
        }
        if (request.getUserPrincipal() != null) {
            return request.getUserPrincipal().getName();
        }
        return "anonymous";
    }
}
