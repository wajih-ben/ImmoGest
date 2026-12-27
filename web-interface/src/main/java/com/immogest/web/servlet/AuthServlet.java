package com.immogest.web.servlet;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.support.FlashMessages;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Handles sign-in page rendering (ClerkJS) and session logout.
 */
@WebServlet(urlPatterns = {"/connexion", "/deconnexion"})
public class AuthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("/deconnexion".equals(request.getServletPath())) {
            response.sendRedirect(request.getContextPath() + "/accueil");
            return;
        }
        FlashMessages.consume(request);
        request.getRequestDispatcher("/WEB-INF/jsp/auth/login.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if ("/deconnexion".equals(request.getServletPath())) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            Cookie cleared = new Cookie(ClerkJwtAuthenticationMechanism.CLERK_SESSION_COOKIE, "");
            cleared.setPath("/");
            cleared.setMaxAge(0);
            cleared.setHttpOnly(true);
            cleared.setSecure(request.isSecure());
            cleared.setAttribute("SameSite", "Lax");
            response.addCookie(cleared);
            FlashMessages.info(request, "auth.logged_out", null);
            response.sendRedirect(request.getContextPath() + "/accueil");
            return;
        }
        response.sendRedirect(request.getContextPath() + "/connexion");
    }
}
