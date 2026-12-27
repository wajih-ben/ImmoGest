package com.immogest.web.support;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Maps domain/persistence exceptions to safe HTTP status codes and generic error views
 * without ever exposing stack traces or private portfolio details.
 */
public final class WebErrorSupport {

    private static final Logger LOGGER = Logger.getLogger(WebErrorSupport.class.getName());

    private WebErrorSupport() {
    }

    public static int statusFor(Throwable throwable) {
        while (throwable instanceof jakarta.ejb.EJBException && throwable.getCause() != null) {
            throwable = throwable.getCause();
        }
        if (throwable instanceof com.immogest.web.security.ClerkProfileClient.ProfileUnavailableException) {
            return HttpServletResponse.SC_SERVICE_UNAVAILABLE;
        }
        if (throwable instanceof SecurityException) {
            return HttpServletResponse.SC_FORBIDDEN;
        }
        if (throwable instanceof EntityNotFoundException) {
            return HttpServletResponse.SC_NOT_FOUND;
        }
        if (throwable instanceof OptimisticLockException) {
            return HttpServletResponse.SC_CONFLICT;
        }
        if (throwable instanceof IllegalArgumentException || throwable instanceof IllegalStateException) {
            return HttpServletResponse.SC_BAD_REQUEST;
        }
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }

    public static String viewForStatus(int status) {
        return switch (status) {
            case HttpServletResponse.SC_SERVICE_UNAVAILABLE -> "/WEB-INF/jsp/error/503.jsp";
            case HttpServletResponse.SC_FORBIDDEN -> "/WEB-INF/jsp/error/403.jsp";
            case HttpServletResponse.SC_NOT_FOUND -> "/WEB-INF/jsp/error/404.jsp";
            case HttpServletResponse.SC_CONFLICT -> "/WEB-INF/jsp/error/409.jsp";
            default -> "/WEB-INF/jsp/error/500.jsp";
        };
    }

    public static void handle(HttpServletRequest request, HttpServletResponse response, Throwable throwable)
            throws ServletException, IOException {
        int status = statusFor(throwable);
        if (status >= 500) {
            Object corr = request.getAttribute("correlationId");
            LOGGER.log(Level.SEVERE, "Unhandled error correlationId=" + corr, throwable);
        }
        response.setStatus(status);
        request.setAttribute("errorCode", status);
        if (status == HttpServletResponse.SC_CONFLICT) {
            request.setAttribute("errorMessageKey", "error.409.detail");
        } else if (status == HttpServletResponse.SC_FORBIDDEN) {
            request.setAttribute("errorMessageKey", "error.403.detail");
        } else if (status == HttpServletResponse.SC_NOT_FOUND) {
            request.setAttribute("errorMessageKey", "error.404.detail");
        } else if (status == HttpServletResponse.SC_BAD_REQUEST && throwable.getMessage() != null) {
            request.setAttribute("errorDetail", throwable.getMessage());
        } else if (status != HttpServletResponse.SC_SERVICE_UNAVAILABLE) {
            request.setAttribute("errorMessageKey", "error.500.detail");
        }
        request.getRequestDispatcher(viewForStatus(status)).forward(request, response);
    }
}
