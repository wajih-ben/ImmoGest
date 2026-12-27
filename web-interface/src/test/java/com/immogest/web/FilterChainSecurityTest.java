package com.immogest.web;

import com.immogest.web.config.WebAppConfig;
import com.immogest.web.filter.CsrfFilter;
import com.immogest.web.filter.EncodingAndCorrelationFilter;
import com.immogest.web.filter.RequestLoggingFilter;
import com.immogest.web.filter.SecurityHeadersFilter;
import com.immogest.web.security.CsrfTokens;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FilterChainSecurityTest {

    @Test
    void encodingFilterForcesUtf8AndSanitizesCorrelationId() throws Exception {
        EncodingAndCorrelationFilter filter = new EncodingAndCorrelationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getHeader("X-Correlation-Id")).thenReturn("bad\r\nid with spaces");

        filter.doFilter(req, res, chain);

        verify(req).setCharacterEncoding("UTF-8");
        verify(res).setCharacterEncoding("UTF-8");
        verify(res).setHeader(eq("X-Correlation-Id"), argThat(val -> val != null && val.matches("[A-Za-z0-9._-]+")));
        verify(chain).doFilter(req, res);
    }

    @Test
    void securityHeadersFilterSetsDefensiveHeadersWithoutUnsafeInlineScript() throws Exception {
        WebAppConfig config = new WebAppConfig(Map.of(
                "CLERK_ISSUER_URL", "https://example.clerk.accounts.dev"
        )::get);
        SecurityHeadersFilter filter = new SecurityHeadersFilter(config);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(req.isSecure()).thenReturn(true);

        filter.doFilter(req, res, chain);

        verify(res).setHeader("X-Content-Type-Options", "nosniff");
        verify(res).setHeader("X-Frame-Options", "DENY");
        verify(res).setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        verify(res).setHeader(eq("Content-Security-Policy"), argThat(csp ->
                csp.contains("default-src 'self'")
                        && csp.contains("script-src 'self'")
                        && !csp.contains("script-src 'self' 'unsafe-inline'")
                        && csp.matches(".*script-src [^;]*https://example\\.clerk\\.accounts\\.dev.*")
                        && csp.matches("(?i).*style-src [^;]*'unsafe-inline'.*")
                        && !csp.matches(".*script-src [^;]*'unsafe-inline'.*")
                        && csp.contains("https://example.clerk.accounts.dev")));
        verify(chain).doFilter(eq(req), argThat(r -> r instanceof HttpServletResponse));
    }

    @Test
    void securityHeadersFilterAddsSameSiteLaxToSetCookie() throws Exception {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        doAnswer(inv -> {
            ((HttpServletResponse) inv.getArgument(1))
                    .addHeader("Set-Cookie", "JSESSIONID=test; path=/immogest; HttpOnly");
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilter(req, res, chain);

        verify(res).addHeader("Set-Cookie",
                "JSESSIONID=test; path=/immogest; HttpOnly; SameSite=Lax");
    }

    @Test
    void securityHeadersFilterAddsSecureAndHstsOnlyOnHttps() throws Exception {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(req.isSecure()).thenReturn(true);
        doAnswer(inv -> {
            ((HttpServletResponse) inv.getArgument(1))
                    .addHeader("Set-Cookie", "JSESSIONID=test; path=/immogest; HttpOnly");
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilter(req, res, chain);

        verify(res).setHeader("Strict-Transport-Security",
                "max-age=31536000; includeSubDomains");
        verify(res).addHeader("Set-Cookie",
                "JSESSIONID=test; path=/immogest; HttpOnly; SameSite=Lax; Secure");
    }

    @Test
    void securityHeadersFilterKeepsHttpDemoWithoutSecureOrHsts() throws Exception {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(req.isSecure()).thenReturn(false);
        doAnswer(inv -> {
            ((HttpServletResponse) inv.getArgument(1))
                    .addHeader("Set-Cookie", "JSESSIONID=test; path=/immogest; HttpOnly");
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilter(req, res, chain);

        verify(res, never()).setHeader(eq("Strict-Transport-Security"), anyString());
        verify(res).addHeader("Set-Cookie",
                "JSESSIONID=test; path=/immogest; HttpOnly; SameSite=Lax");
    }

    @Test
    void loggingFilterExecutesChain() throws Exception {
        RequestLoggingFilter filter = new RequestLoggingFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getRequestURI()).thenReturn("/immogest/biens");
        when(res.getStatus()).thenReturn(200);

        filter.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
    }

    @Test
    void csrfFilterRejectsPostWithoutTokenWith403() throws Exception {
        CsrfFilter filter = new CsrfFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mockSession();
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(true)).thenReturn(session);
        when(req.getSession(false)).thenReturn(session);
        when(req.getRequestDispatcher(CsrfFilter.VIEW_403)).thenReturn(dispatcher);

        filter.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void csrfFilterAllowsPostWithValidSessionToken() throws Exception {
        CsrfFilter filter = new CsrfFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mockSession();
        String token = CsrfTokens.getOrCreate(session);

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(true)).thenReturn(session);
        when(req.getSession(false)).thenReturn(session);
        when(req.getParameter(CsrfTokens.PARAM_NAME)).thenReturn(token);

        filter.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
        verify(res, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    void csrfFilterAllowsBearerApiPostWithoutCsrfTokenOrSession() throws Exception {
        CsrfFilter filter = new CsrfFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getRequestURI()).thenReturn("/immogest/api/v1/biens");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getHeader("Authorization")).thenReturn("Bearer jeton-de-test");

        filter.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
        verify(req, never()).getSession(true);
        verify(res, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    void csrfFilterStillRejectsCookieApiPostWithoutToken() throws Exception {
        CsrfFilter filter = new CsrfFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mockSession();
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getRequestURI()).thenReturn("/immogest/api/v1/biens");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(false)).thenReturn(session);
        when(req.getRequestDispatcher(CsrfFilter.VIEW_403)).thenReturn(dispatcher);

        filter.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(any(), any());
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
