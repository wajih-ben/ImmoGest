package com.immogest.web.servlet;

import com.immogest.web.filter.EncodingAndCorrelationFilter;
import com.immogest.web.portal.AccountantRentsService;
import com.immogest.web.portal.E3PortalClient;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.UiReferenceService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Portal route for COMPTABLE (/comptable/loyers).
 */
@WebServlet("/comptable/loyers")
public class AccountantRentsServlet extends HttpServlet {

    public static final String VIEW = "/WEB-INF/jsp/comptable/loyers.jsp";

    @EJB
    private AccountantRentsService rentsService;

    @EJB
    private E3PortalClient e3Client;

    @EJB
    private UiReferenceService references;

    public AccountantRentsServlet() {
    }

    public AccountantRentsServlet(AccountantRentsService rentsService, E3PortalClient e3Client) {
        this.rentsService = rentsService;
        this.e3Client = e3Client;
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
        if (!Role.COMPTABLE.equals(user.role())) {
            WebErrorSupport.handle(request, response, new SecurityException("Accountant role required"));
            return;
        }
        try {
            String jwt = extractJwt(request);
            String correlationId = String.valueOf(request.getAttribute(EncodingAndCorrelationFilter.ATTR_CORRELATION_ID));
            var leases = rentsService.listActiveAndRecentLeases();
            List<Long> bailIds = leases.stream().map(AccountantRentsService.LeaseRentSummaryDto::bailId).toList();
            var portalData = e3Client.fetchAccountantPortal(jwt, correlationId, bailIds);
            request.setAttribute("leases", leases);
            request.setAttribute("rentCalls", portalData.rentCalls());
            request.setAttribute("overdueCases", portalData.overdueCases());
            if (references != null) {
                request.setAttribute("leaseLabels", references.leaseLabels(portalData.rentCalls().items().stream()
                        .map(E3PortalClient.RentCallItem::bailId).toList()));
            }
            request.setAttribute("rentCallPeriods", portalData.rentCalls().items().stream()
                    .filter(item -> item.id() != null && item.periode() != null)
                    .collect(java.util.stream.Collectors.toMap(E3PortalClient.RentCallItem::id,
                            E3PortalClient.RentCallItem::periode, (first, ignored) -> first)));
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        return attr instanceof CurrentUserView view ? view : CurrentUserView.anonymous();
    }

    private static String extractJwt(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = auth.substring(7).trim();
            if (!token.isEmpty()) return token;
        }
        if (request.getCookies() != null) {
            for (var c : request.getCookies()) {
                if (ClerkJwtAuthenticationMechanism.CLERK_SESSION_COOKIE.equals(c.getName())
                        && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue().trim();
                }
            }
        }
        return null;
    }
}
