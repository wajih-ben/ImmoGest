package com.immogest.web.servlet;

import com.immogest.web.portal.TenantHomeService;
import com.immogest.web.portal.TenantHomeService.TenantHomeView;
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
 * Tenant portal for the reserved or rented home.
 * Route: GET /locataire/mon-logement
 */
@WebServlet("/locataire/mon-logement")
public class TenantHomeServlet extends HttpServlet {

    public static final String VIEW = "/WEB-INF/jsp/locataire/mon-logement.jsp";

    @EJB
    private TenantHomeService tenantHomeService;

    public TenantHomeServlet() {
    }

    public TenantHomeServlet(TenantHomeService tenantHomeService) {
        this.tenantHomeService = tenantHomeService;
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
        if (!Role.LOCATAIRE.equals(user.role())) {
            WebErrorSupport.handle(request, response, new SecurityException("Tenant role required"));
            return;
        }
        try {
            TenantHomeView view = tenantHomeService.loadForSubject(user.subject());
            request.setAttribute("tenantHome", view);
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
