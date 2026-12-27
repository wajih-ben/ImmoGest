package com.immogest.ms.rentservice.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/** S-04 : jeton technique service-a-service, endpoint interne dedie. */
class ServiceTokenAuthenticationFilterTest {

    private static final String TOKEN = "jeton-de-test-service";

    private final ServiceTokenAuthenticationFilter filter =
            new ServiceTokenAuthenticationFilter(TOKEN,
                    request -> "POST".equals(request.getMethod())
                            && "/api/v1/rents/schedules".equals(request.getRequestURI()));

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest scheduleRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/v1/rents/schedules");
        request.setRequestURI("/api/v1/rents/schedules");
        return request;
    }

    @Test
    void validServiceTokenGrantsTechnicalServiceRole() throws Exception {
        MockHttpServletRequest request = scheduleRequest();
        request.addHeader(ServiceTokenAuthenticationFilter.HEADER, TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();
        FilterChain chain = (req, res) -> chained.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(chained.get());
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(ServiceTokenAuthenticationFilter.SERVICE_PRINCIPAL, authentication.getName());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(a -> ServiceTokenAuthenticationFilter.SERVICE_AUTHORITY.equals(a.getAuthority())));
    }

    @Test
    void wrongServiceTokenIsRejected401() throws Exception {
        MockHttpServletRequest request = scheduleRequest();
        request.addHeader(ServiceTokenAuthenticationFilter.HEADER, "mauvais-jeton");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertEquals(401, response.getStatus());
        assertTrue(!chained.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void validTokenOnOtherEndpointIsRejected401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/api/v1/rents/loyers");
        request.setRequestURI("/api/v1/rents/loyers");
        request.addHeader(ServiceTokenAuthenticationFilter.HEADER, TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertEquals(401, response.getStatus());
        assertTrue(!chained.get());
    }

    @Test
    void noServiceTokenLeavesJwtPathUntouched() throws Exception {
        MockHttpServletRequest request = scheduleRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertTrue(chained.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
