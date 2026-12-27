package com.immogest.web.servlet;

import com.immogest.core.dto.DelegationDto;
import com.immogest.core.ejb.PortfolioDelegationService;
import com.immogest.core.entity.Utilisateur;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * F-35 : Delegation temporaire de portefeuille entre gestionnaires (1 a 30 jours).
 */
@WebServlet({"/gestion/delegations", "/admin/delegations"})
public class PortfolioDelegationServlet extends HttpServlet {

    public static final String VIEW_DELEGATIONS = "/WEB-INF/jsp/gestion/delegations.jsp";

    @EJB
    private PortfolioDelegationService delegationService;

    public PortfolioDelegationServlet() {
    }

    public PortfolioDelegationServlet(PortfolioDelegationService delegationService) {
        this.delegationService = delegationService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        try {
            List<DelegationDto> delegations = delegationService.listDelegations();
            List<Utilisateur> managers = delegationService.listActiveManagers();
            request.setAttribute("delegations", delegations);
            request.setAttribute("managers", managers);
            request.getRequestDispatcher(VIEW_DELEGATIONS).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = FormInputs.trimToNull(request.getParameter("action"));
        String redirectTarget = request.getContextPath() + request.getServletPath();
        try {
            if ("revoke".equalsIgnoreCase(action)) {
                long delegationId = parseRequiredLong(request.getParameter("delegationId"));
                delegationService.revokeDelegation(delegationId);
                FlashMessages.success(request, "delegation.revoked", "Delegation #" + delegationId + " revoquee");
            } else {
                long sourceId = parseRequiredLong(request.getParameter("sourceId"));
                long targetId = parseRequiredLong(request.getParameter("targetId"));
                LocalDate dateDebut = LocalDate.parse(requireText(request.getParameter("dateDebut"), "dateDebut"));
                LocalDate dateFin = LocalDate.parse(requireText(request.getParameter("dateFin"), "dateFin"));
                String motif = FormInputs.trimToNull(request.getParameter("motif"));

                DelegationDto created = delegationService.createDelegation(
                        sourceId, targetId, dateDebut, dateFin, motif);
                FlashMessages.success(request, "delegation.created",
                        "Delegation #" + created.id() + " activee");
            }
            response.sendRedirect(redirectTarget);
        } catch (RuntimeException ex) {
            FlashMessages.error(request, "delegation.error", ex.getMessage());
            response.sendRedirect(redirectTarget);
        }
    }

    private static long parseRequiredLong(String raw) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            throw new IllegalArgumentException("Identifiant requis");
        }
        return Long.parseLong(trimmed);
    }

    private static String requireText(String raw, String field) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            throw new IllegalArgumentException("Champ obligatoire : " + field);
        }
        return trimmed;
    }
}
