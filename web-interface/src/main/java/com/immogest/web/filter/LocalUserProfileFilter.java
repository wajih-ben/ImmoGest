package com.immogest.web.filter;

import com.immogest.web.security.*;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.logging.Logger;

/** Runs after RBAC, before protected application services need a local user foreign key. */
public class LocalUserProfileFilter implements Filter {
    private static final Logger LOGGER = Logger.getLogger(LocalUserProfileFilter.class.getName());
    @EJB private LocalUserProfileService profiles;
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        Object value = req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        String path = req.getRequestURI().substring(req.getContextPath().length());
        boolean publicBrowse = path.equals("/accueil") || path.equals("/biens") || path.startsWith("/biens/");
        boolean profilePage = !path.equals("/dashboard/metrics") && (publicBrowse
                || path.startsWith("/admin/")
                || path.equals("/dashboard") || path.startsWith("/dashboard/")
                || path.equals("/messages") || path.startsWith("/messages/")
                || path.startsWith("/gestion/")
                || path.startsWith("/agent/")
                || path.startsWith("/locataire/")
                || path.startsWith("/technicien/")
                || path.startsWith("/proprietaire/")
                || path.startsWith("/comptable/"));
        if (profilePage && value instanceof CurrentUserView user && user.authenticated()) {
            try {
                req.setAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER, com.immogest.web.support.RequestPerformance.measure("profile", () -> profiles.ensureProfile(user,
                        req.getAttribute(LocalUserProfileService.REQUEST_ACCOUNT) instanceof LocalUserProfileService.AccountLookup lookup ? lookup : null)));
            } catch (RuntimeException ex) {
                if (publicBrowse && WebErrorSupport.statusFor(ex) == HttpServletResponse.SC_SERVICE_UNAVAILABLE) {
                    LOGGER.warning("Transient profile sync skipped on public page " + path + " for " + user.subject());
                } else {
                    WebErrorSupport.handle(req, res, ex);
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
