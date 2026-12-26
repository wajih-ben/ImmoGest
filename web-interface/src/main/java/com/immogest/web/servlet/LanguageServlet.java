package com.immogest.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Set;

/**
 * Switches the user's interface locale (fr/en) via POST + CSRF and safe local redirect.
 */
@WebServlet("/langue")
public class LanguageServlet extends HttpServlet {

    public static final String SESSION_LOCALE_ATTR = "immogest.locale";
    private static final Set<String> SUPPORTED = Set.of("fr", "en");

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String lang = request.getParameter("lang");
        if (lang != null && SUPPORTED.contains(lang.trim().toLowerCase())) {
            request.getSession(true).setAttribute(SESSION_LOCALE_ATTR, lang.trim().toLowerCase());
        }
        String target = safeRedirectTarget(request, request.getParameter("redirect"));
        response.sendRedirect(target);
    }

    static String safeRedirectTarget(HttpServletRequest request, String rawRedirect) {
        String fallback = request.getContextPath() + "/accueil";
        if (rawRedirect == null || rawRedirect.isBlank()) {
            return fallback;
        }
        String candidate = rawRedirect.trim();
        if (!candidate.startsWith("/") || candidate.startsWith("//") || candidate.contains("://")
                || candidate.contains("\r") || candidate.contains("\n")) {
            return fallback;
        }
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && !candidate.startsWith(ctx + "/") && !candidate.equals(ctx)) {
            return ctx + candidate;
        }
        return candidate;
    }
}
