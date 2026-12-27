package com.immogest.web.filter;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.ClerkPrincipal;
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
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Enforces server-side RBAC on protected web routes (S-06).
 * Hiding a menu link is never treated as access control.
 */
public class RoleAuthorizationFilter implements Filter {

    public static final String VIEW_403 = "/WEB-INF/jsp/error/403.jsp";
    private static final Logger LOGGER = Logger.getLogger(RoleAuthorizationFilter.class.getName());

    private static final Map<String, Set<String>> ROUTE_ROLES = Map.of(
            "/admin", Set.of(Role.ADMIN),
            "/gestion", Set.of(Role.GESTIONNAIRE),
            "/agent", Set.of(Role.AGENT_VISITE),
            "/locataire", Set.of(Role.LOCATAIRE),
            "/technicien", Set.of(Role.TECHNICIEN),
            "/proprietaire", Set.of(Role.PROPRIETAIRE),
            "/comptable", Set.of(Role.COMPTABLE),
            "/dashboard", Set.of(Role.ADMIN, Role.GESTIONNAIRE, Role.PROPRIETAIRE, Role.COMPTABLE),
            "/messages", Role.ALL
    );

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (!(req instanceof HttpServletRequest httpReq) || !(res instanceof HttpServletResponse httpRes)) {
            chain.doFilter(req, res);
            return;
        }

        String path = normalizedPath(httpReq);
        if ("/admin/notifications/relay".equals(path)
                && com.immogest.web.servlet.NotificationRelayServlet.hasValidRelayKey(httpReq)) {
            chain.doFilter(req, res);
            return;
        }
        Set<String> requiredRoles = requiredRolesFor(path);
        if (requiredRoles == null) {
            chain.doFilter(req, res);
            return;
        }

        CurrentUserView user = currentUser(httpReq);
        if (!user.authenticated()) {
            if (expectsJson(httpReq)) {
                httpRes.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            } else {
                httpRes.sendRedirect(httpReq.getContextPath() + "/connexion");
            }
            return;
        }

        boolean allowed = requiredRoles.stream().anyMatch(role -> user.hasRole(role) || httpReq.isUserInRole(role));
        if (!allowed) {
            String correlationId = String.valueOf(httpReq.getAttribute(EncodingAndCorrelationFilter.ATTR_CORRELATION_ID));
            LOGGER.warning(() -> String.format("Access denied (403) correlationId=%s user=%s role=%s path=%s",
                    correlationId, user.subject(), user.role(), path));
            httpRes.setStatus(HttpServletResponse.SC_FORBIDDEN);
            httpReq.setAttribute("errorCode", 403);
            httpReq.getRequestDispatcher(VIEW_403).forward(httpReq, httpRes);
            return;
        }

        chain.doFilter(req, res);
    }

    static Set<String> requiredRolesFor(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, Set<String>> entry : ROUTE_ROLES.entrySet()) {
            String prefix = entry.getKey();
            if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String normalizedPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        if (uri == null) {
            return "";
        }
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (attr instanceof CurrentUserView view) {
            return view;
        }
        if (request.getUserPrincipal() instanceof ClerkPrincipal principal
                && Role.normalize(principal.role()).isPresent()) {
            return new CurrentUserView(true, principal.subject(), principal.role(),
                    principal.displayName(), principal.email());
        }
        if (request.getUserPrincipal() != null) {
            // S-02: a principal without a known role gets no authority.
            // Never fall back to a default role such as LOCATAIRE.
            return Role.ALL.stream().filter(request::isUserInRole).findFirst()
                    .map(role -> new CurrentUserView(true, request.getUserPrincipal().getName(), role,
                            request.getUserPrincipal().getName(), null))
                    .orElseGet(CurrentUserView::anonymous);
        }
        return CurrentUserView.anonymous();
    }

    private static boolean expectsJson(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("application/json");
    }
}
