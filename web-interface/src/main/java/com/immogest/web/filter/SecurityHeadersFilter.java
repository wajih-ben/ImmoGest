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
            // S-13 : SameSite=Lax sur les cookies que nous emettons, plus
            // Secure quand la requete est reellement HTTPS (HSTS ci-dessus).
            // En HTTP local, ni Secure ni HSTS : la demo n'est pas cassee.
            // WildFly 31 ignore SessionCookieConfig.setAttribute et rejette
            // <attribute> dans web.xml, donc on reecrit Set-Cookie ici.
            SameSiteResponseWrapper wrapped =
                    new SameSiteResponseWrapper(httpRes, httpReq.isSecure());
            chain.doFilter(req, wrapped);
            wrapped.applySameSiteToPendingCookies();
            return;
        }
        chain.doFilter(req, res);
    }

    static String withSameSite(String setCookieValue) {
        return withCookieAttributes(setCookieValue, false);
    }

    /** Ajoute SameSite=Lax, et Secure si la requete est HTTPS (S-13). */
    static String withCookieAttributes(String setCookieValue, boolean secure) {
        if (setCookieValue == null) {
            return null;
        }
        String lower = setCookieValue.toLowerCase(Locale.ROOT);
        String result = setCookieValue;
        if (!lower.contains("samesite=")) {
            result += "; SameSite=Lax";
        }
        if (secure && !lower.contains("; secure") && !lower.endsWith("secure")) {
            result += "; Secure";
        }
        return result;
    }

    private static final class SameSiteResponseWrapper extends HttpServletResponseWrapper {
        private final boolean secure;

        SameSiteResponseWrapper(HttpServletResponse response, boolean secure) {
            super(response);
            this.secure = secure;
        }

        @Override
        public void addHeader(String name, String value) {
            super.addHeader(name, "Set-Cookie".equalsIgnoreCase(name)
                    ? withCookieAttributes(value, secure) : value);
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, "Set-Cookie".equalsIgnoreCase(name)
                    ? withCookieAttributes(value, secure) : value);
        }

        @Override
        public void addCookie(Cookie cookie) {
            if (cookie.getAttribute("SameSite") == null) {
                cookie.setAttribute("SameSite", "Lax");
            }
            if (secure) {
                cookie.setSecure(true);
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
                String value = withCookieAttributes(cookie, secure); 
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
