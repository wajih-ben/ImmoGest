package com.immogest.ms.maintenanceservice.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class CorrelationIdLoggingFilterTest {

    @Test
    void propagatesCorrelationIdToMdcAndResponseThenClears() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getHeader("X-Correlation-Id")).thenReturn("test-corr-085");
        when(request.getMethod()).thenReturn("GET");
        when(request.getRequestURI()).thenReturn("/actuator/health");
        when(response.getStatus()).thenReturn(200);
        String[] seenInChain = new String[1];
        FilterChain chain = (req, res) -> seenInChain[0] = MDC.get("correlationId");
        new CorrelationIdLoggingFilter().doFilter(request, response, chain);
        assertEquals("test-corr-085", seenInChain[0]);
        verify(response).setHeader("X-Correlation-Id", "test-corr-085");
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void sanitizeRejectsUnsafeValues() {
        assertNull(CorrelationIdLoggingFilter.sanitize("bad value with spaces"));
        assertNull(CorrelationIdLoggingFilter.sanitize("x".repeat(65)));
        assertEquals("abc-123", CorrelationIdLoggingFilter.sanitize(" abc-123 "));
    }
}
