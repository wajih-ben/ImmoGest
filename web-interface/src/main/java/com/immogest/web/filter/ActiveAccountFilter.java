package com.immogest.web.filter;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.LocalUserProfileService;
import jakarta.ejb.EJB;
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
 * 0.77: a locally deactivated account (utilisateur.actif = false) is cut
 * off everywhere, web routes and API alike, even with a still-valid Clerk
 * JWT. Runs before RBAC and profile resolution. Public pages, assets, the
 * login page and the keyed notification relay stay reachable so a
 * deactivated user can still see the public site and sign out.
 */
public class ActiveAccountFilter implements Filter {

    private static final Logger LOGGER = Logger.getLogger(ActiveAccountFilter.class.getName());

    @EJB
    private LocalUserProfileService profiles;

    public ActiveAccountFilter() {
    }

    ActiveAccountFilter(LocalUserProfileService profiles) {
        this.profiles = profiles;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (!(req instanceof HttpServletRequest httpReq)
                || !(res instanceof HttpServletResponse httpRes)) {
            chain.doFilter(req, res);
            return;
        }
        Object attr = httpReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (!(attr instanceof CurrentUserView user) || !user.authenticated()
                || isPublicPath(normalizedPath(httpReq))) {
            chain.doFilter(req, res);
            return;
        }
        LocalUserProfileService.AccountLookup account = profiles == null ? null
                : com.immogest.web.support.RequestPerformance.measure("account-sql", () -> profiles.lookupAccount(user.subject()));
        if (account != null) httpReq.setAttribute(LocalUserProfileService.REQUEST_ACCOUNT, account);
        if (account != null && account.deactivated()) {
            LOGGER.warning(() -> "Deactivated account rejected (403) user=" + user.subject()
                    + " path=" + normalizedPath(httpReq));
            if (expectsJson(httpReq)) {
                httpRes.sendError(HttpServletResponse.SC_FORBIDDEN);
            } else {
                httpRes.setStatus(HttpServletResponse.SC_FORBIDDEN);
                httpReq.setAttribute("errorCode", 403);
                httpReq.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)
                        .forward(httpReq, httpRes);
            }
            return;
        }
        chain.doFilter(req, res);
    }

    static boolean isPublicPath(String path) {
        return path == null || path.isEmpty() || "/".equals(path)
                || "/accueil".equals(path)
                || "/biens".equals(path) || path.startsWith("/biens/")
                || "/connexion".equals(path) || path.startsWith("/connexion/")
                || "/deconnexion".equals(path)
                || path.startsWith("/assets/")
                || "/admin/notifications/relay".equals(path);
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

    private static boolean expectsJson(HttpServletRequest request) {
        String path = normalizedPath(request);
        if (path.startsWith("/api/")) {
            return true;
        }
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("application/json");
    }
}
