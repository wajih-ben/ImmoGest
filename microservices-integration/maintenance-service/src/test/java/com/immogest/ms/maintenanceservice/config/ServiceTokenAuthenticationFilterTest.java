package com.immogest.ms.maintenanceservice.config;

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
                    request -> "GET".equals(request.getMethod())
                            && request.getRequestURI().matches(
                                    "/api/v1/maintenance/diagnostics/biens/[0-9]+/eligibility"));

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest eligibilityRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/api/v1/maintenance/diagnostics/biens/42/eligibility");
        request.setRequestURI("/api/v1/maintenance/diagnostics/biens/42/eligibility");
        return request;
    }

    @Test
    void validServiceTokenGrantsTechnicalServiceRole() throws Exception {
        MockHttpServletRequest request = eligibilityRequest();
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
        MockHttpServletRequest request = eligibilityRequest();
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
                "GET", "/api/v1/maintenance/interventions");
        request.setRequestURI("/api/v1/maintenance/interventions");
        request.addHeader(ServiceTokenAuthenticationFilter.HEADER, TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertEquals(401, response.getStatus());
        assertTrue(!chained.get());
    }

    @Test
    void noServiceTokenLeavesJwtPathUntouched() throws Exception {
        MockHttpServletRequest request = eligibilityRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertTrue(chained.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void unconfiguredServiceTokenRejectsAnyPresentedToken() throws Exception {
        ServiceTokenAuthenticationFilter unconfigured =
                new ServiceTokenAuthenticationFilter("", request -> true);
        MockHttpServletRequest request = eligibilityRequest();
        request.addHeader(ServiceTokenAuthenticationFilter.HEADER, TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();

        unconfigured.doFilter(request, response, (req, res) -> { });

        assertEquals(401, response.getStatus());
    }
}
