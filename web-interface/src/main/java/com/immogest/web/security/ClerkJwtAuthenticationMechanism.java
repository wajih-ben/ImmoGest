package com.immogest.web.security;

import jakarta.annotation.security.DeclareRoles;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.CallerPrincipal;
import jakarta.security.enterprise.authentication.mechanism.http.HttpAuthenticationMechanism;
import jakarta.security.enterprise.authentication.mechanism.http.HttpMessageContext;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;
import java.util.Set;

/**
 * Jakarta Security authentication mechanism bridging Clerk JWTs (Bearer or __session cookie)
 * to WildFly's CallerPrincipal and @RolesAllowed EJB security context.
 */
@ApplicationScoped
@DeclareRoles({
        Role.ADMIN,
        Role.GESTIONNAIRE,
        Role.AGENT_VISITE,
        Role.TECHNICIEN,
        Role.PROPRIETAIRE,
        Role.COMPTABLE,
        Role.LOCATAIRE
})
public class ClerkJwtAuthenticationMechanism implements HttpAuthenticationMechanism {

    public static final String REQUEST_ATTR_CURRENT_USER = "currentUser";
    public static final String CLERK_SESSION_COOKIE = "__session";

    private final ClerkJwtVerifier verifier;

    public ClerkJwtAuthenticationMechanism() {
        this(new ClerkJwtVerifier());
    }

    private ClerkJwtAuthenticationMechanism(ClerkJwtVerifier verifier) {
        this.verifier = verifier;
    }

    public static ClerkJwtAuthenticationMechanism withVerifier(ClerkJwtVerifier verifier) {
        return new ClerkJwtAuthenticationMechanism(verifier);
    }

    @Override
    public AuthenticationStatus validateRequest(HttpServletRequest request,
                                                HttpServletResponse response,
                                                HttpMessageContext httpMessageContext) {
        String token = extractToken(request);
        if (token == null) {
            request.setAttribute(REQUEST_ATTR_CURRENT_USER, CurrentUserView.anonymous());
            if (isProtectedApi(request)) {
                return httpMessageContext.responseUnauthorized();
            }
            return httpMessageContext.doNothing();
        }

        Optional<ClerkJwtVerifier.VerifiedToken> verified = verifier.verify(token);
        if (verified.isEmpty()) {
            request.setAttribute(REQUEST_ATTR_CURRENT_USER, CurrentUserView.anonymous());
            if (isApiOrAjax(request)) {
                return httpMessageContext.responseUnauthorized();
            }
            return httpMessageContext.doNothing();
        }

        ClerkJwtVerifier.VerifiedToken user = verified.get();
        request.setAttribute(REQUEST_ATTR_CURRENT_USER, new CurrentUserView(
                true, user.subject(), user.role(), user.displayName(), user.email()
        ));
        return httpMessageContext.notifyContainerAboutLogin(
                new CallerPrincipal(user.subject()),
                Set.of(user.role())
        );
    }

    static String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String candidate = authHeader.substring(7).trim();
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (CLERK_SESSION_COOKIE.equals(cookie.getName())
                        && cookie.getValue() != null
                        && !cookie.getValue().isBlank()) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }

    private static boolean isApiOrAjax(HttpServletRequest request) {
        if (path(request).startsWith("/api/")) {
            return true;
        }
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("application/json");
    }

    /**
     * Every API endpoint requires a Clerk JWT, except the two public read-only
     * reference/search endpoints explicitly exposed without authentication:
     * property search and property types. A presented but invalid token is
     * still rejected everywhere (fail closed), including on those endpoints.
     */
    static boolean isProtectedApi(HttpServletRequest request) {
        String path = path(request);
        if (!path.startsWith("/api/")) {
            return false;
        }
        boolean publicRead = "GET".equalsIgnoreCase(request.getMethod())
                && ("/api/v1/biens".equals(path)
                || "/api/v1/referentiels/types-bien".equals(path));
        return !publicRead;
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (uri != null) {
            if (context != null && !context.isEmpty() && uri.startsWith(context)) {
                return uri.substring(context.length());
            }
            return uri;
        }
        String servletPath = request.getServletPath();
        return servletPath == null ? "" : servletPath;
    }
}
