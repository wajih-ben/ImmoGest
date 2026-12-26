package com.immogest.web.servlet;

import com.immogest.web.support.WebErrorSupport;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Handles container error dispatches cleanly without exposing stack traces.
 */
@WebServlet("/erreur")
public class ErrorPageServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Object statusAttr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = statusAttr instanceof Integer code ? code : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        response.setStatus(status);
        request.setAttribute("errorCode", status);
        request.getRequestDispatcher(WebErrorSupport.viewForStatus(status)).forward(request, response);
    }
}
