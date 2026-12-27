package com.immogest.web.filter;

import com.immogest.web.config.WebAppConfig;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;

/**
 * Filter 2: Adds defensive HTTP security headers (S-12) without relying on inline scripts or CDNs.
 */
public class SecurityHeadersFilter implements Filter {

    private final WebAppConfig config;

    public SecurityHeadersFilter() {
        this(new WebAppConfig());
    }

    public SecurityHeadersFilter(WebAppConfig config) {
        this.config = config;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (req instanceof HttpServletRequest httpReq && res instanceof HttpServletResponse httpRes) {
            httpRes.setHeader("X-Content-Type-Options", "nosniff");
            httpRes.setHeader("X-Frame-Options", "DENY");
            httpRes.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
            httpRes.setHeader("Permissions-Policy",
                    "camera=(), microphone=(), geolocation=(), payment=(), usb=(), interest-cohort=()");
            httpRes.setHeader("Cross-Origin-Opener-Policy", "same-origin-allow-popups");
            httpRes.setHeader("X-Permitted-Cross-Domain-Policies", "none");
            httpRes.setHeader("Content-Security-Policy", buildCsp());
            String uri = httpReq.getRequestURI();
            if (uri != null && uri.contains("/assets/")) {
                httpRes.setHeader("Cache-Control", "no-cache, must-revalidate");
            }
            if (httpReq.isSecure()) {
                httpRes.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
            }
            // S-13 : SameSite=Lax sur les cookies que nous emettons. WildFly 31
            // ignore SessionCookieConfig.setAttribute et rejette <attribute>
            // dans web.xml, donc on reecrit l'en-tete Set-Cookie ici.
            SameSiteResponseWrapper wrapped = new SameSiteResponseWrapper(httpRes);
            chain.doFilter(req, wrapped);
            wrapped.applySameSiteToPendingCookies();
            return;
        }
        chain.doFilter(req, res);
    }

    static String withSameSite(String setCookieValue) {
        if (setCookieValue == null
                || setCookieValue.toLowerCase(Locale.ROOT).contains("samesite=")) {
            return setCookieValue;
        }
        return setCookieValue + "; SameSite=Lax";
    }

    private static final class SameSiteResponseWrapper extends HttpServletResponseWrapper {
        SameSiteResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void addHeader(String name, String value) {
            super.addHeader(name, "Set-Cookie".equalsIgnoreCase(name) ? withSameSite(value) : value);
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, "Set-Cookie".equalsIgnoreCase(name) ? withSameSite(value) : value);
        }

        @Override
        public void addCookie(Cookie cookie) {
            if (cookie.getAttribute("SameSite") == null) {
                cookie.setAttribute("SameSite", "Lax");
            }
            super.addCookie(cookie);
        }

        /** Cookies poses par le conteneur (session) hors de ce wrapper. */
        void applySameSiteToPendingCookies() {
            if (isCommitted()) {
                return;
            }
            Collection<String> cookies = getHeaders("Set-Cookie");
            if (cookies == null || cookies.isEmpty()) {
                return;
            }
            java.util.List<String> rewritten = new ArrayList<>();
            boolean changed = false;
            for (String cookie : cookies) {
                String value = withSameSite(cookie);
                changed |= !value.equals(cookie);
                rewritten.add(value);
            }
            if (!changed) {
                return;
            }
            super.setHeader("Set-Cookie", rewritten.get(0));
            for (int i = 1; i < rewritten.size(); i++) {
                super.addHeader("Set-Cookie", rewritten.get(i));
            }
        }
    }

    String buildCsp() {
        String clerkOrigin = config.clerkFrontendApiOrigin();
        String originSuffix = clerkOrigin != null ? " " + clerkOrigin : "";
        String clerkHosts = originSuffix + " https://*.clerk.accounts.dev https://*.clerk.com";

        return String.join("; ",
                "default-src 'self'",
                "script-src 'self'" + clerkHosts + " https://challenges.cloudflare.com",
                // ClerkJS v5 injects runtime CSS-in-JS styles into <head>.
                "style-src 'self' 'unsafe-inline'" + clerkHosts,
                "img-src 'self' data: blob: https://img.clerk.com https://*.clerk.com",
                "font-src 'self' data:" + clerkHosts,
                "connect-src 'self'" + clerkHosts + " ws: wss:",
                "frame-src 'self'" + clerkHosts + " https://challenges.cloudflare.com",
                "worker-src 'self' blob:",
                "object-src 'none'",
                "base-uri 'self'",
                "form-action 'self'" + originSuffix + " https://*.clerk.accounts.dev",
                "frame-ancestors 'none'"
        );
    }
}
