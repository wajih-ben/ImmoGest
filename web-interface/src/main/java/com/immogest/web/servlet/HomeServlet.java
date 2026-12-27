package com.immogest.web.servlet;

import com.immogest.web.support.FlashMessages;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Serves the public/authenticated landing page via forward to WEB-INF/jsp/home.jsp.
 */
@WebServlet(urlPatterns = {"", "/accueil"})
public class HomeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        com.immogest.web.support.RequestPerformance.render(request, response, "/WEB-INF/jsp/home.jsp");
    }
}
