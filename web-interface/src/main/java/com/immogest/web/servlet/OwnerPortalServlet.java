package com.immogest.web.servlet;

import com.immogest.web.portal.OwnerPortalService;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Portal route for PROPRIETAIRE (/proprietaire/biens).
 */
@WebServlet("/proprietaire/biens")
public class OwnerPortalServlet extends HttpServlet {

    public static final String VIEW = "/WEB-INF/jsp/proprietaire/biens.jsp";

    @EJB
    private OwnerPortalService portalService;

    public OwnerPortalServlet() {
    }

    public OwnerPortalServlet(OwnerPortalService portalService) {
        this.portalService = portalService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        CurrentUserView user = currentUser(request);
        if (!user.authenticated()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return;
        }
        if (!Role.PROPRIETAIRE.equals(user.role())) {
            WebErrorSupport.handle(request, response, new SecurityException("Owner role required"));
            return;
        }
        try {
            var portfolio = portalService.loadForSubject(user.subject());
            String selectedId = request.getParameter("bienId");
            if (selectedId != null) {
                var selected = portfolio.properties().stream()
                        .filter(property -> Long.toString(property.id()).equals(selectedId))
                        .findFirst();
                if (selected.isEmpty()) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                request.setAttribute("selectedProperty", selected.get());
            }
            request.setAttribute("portfolio", portfolio);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        return attr instanceof CurrentUserView view ? view : CurrentUserView.anonymous();
    }
}
