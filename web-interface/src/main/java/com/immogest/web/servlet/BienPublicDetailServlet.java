package com.immogest.web.servlet;

import com.immogest.core.ejb.BienSearchService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Public details contain only the same safe fields as the available-property catalog. */
@WebServlet("/biens/*")
public class BienPublicDetailServlet extends HttpServlet {
    public static final String VIEW = "/WEB-INF/jsp/biens/detail.jsp";

    @EJB
    private BienSearchService searchService;

    public BienPublicDetailServlet() {}

    public BienPublicDetailServlet(BienSearchService searchService) {
        this.searchService = searchService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path == null || !path.matches("/[1-9][0-9]*")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            long id = Long.parseLong(path.substring(1));
            var bien = searchService.findAvailable(id);
            if (bien.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            request.setAttribute("bien", bien.get());
            if (request.isUserInRole("GESTIONNAIRE")) {
                request.setAttribute("canManageBien", searchService.canManage(id));
            }
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (NumberFormatException ex) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }
}
