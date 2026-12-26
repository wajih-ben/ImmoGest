package com.immogest.web.filter;

import com.immogest.web.config.WebAppConfig;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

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
            httpRes.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
            httpRes.setHeader("Content-Security-Policy", buildCsp());
            String uri = httpReq.getRequestURI();
            if (uri != null && uri.contains("/assets/")) {
                httpRes.setHeader("Cache-Control", "no-cache, must-revalidate");
            }
            if (httpReq.isSecure()) {
                httpRes.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
            }
        }
        chain.doFilter(req, res);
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
