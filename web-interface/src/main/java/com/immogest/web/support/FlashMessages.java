package com.immogest.web.support;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Stores and consumes one-time PRG (POST -> Redirect -> GET) flash notifications in session.
 */
public final class FlashMessages {

    public static final String SESSION_KEY = "immogest.flash";
    public static final String REQUEST_ATTR = "flashMessage";

    public record Flash(String level, String messageKey, String rawDetail) {
    }

    private FlashMessages() {
    }

    public static void success(HttpServletRequest request, String messageKey, String detail) {
        put(request, new Flash("success", messageKey, detail));
    }

    public static void error(HttpServletRequest request, String messageKey, String detail) {
        put(request, new Flash("error", messageKey, detail));
    }

    public static void info(HttpServletRequest request, String messageKey, String detail) {
        put(request, new Flash("info", messageKey, detail));
    }

    private static void put(HttpServletRequest request, Flash flash) {
        request.getSession(true).setAttribute(SESSION_KEY, flash);
    }

    public static void consume(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        Object attr = session.getAttribute(SESSION_KEY);
        if (attr instanceof Flash flash) {
            request.setAttribute(REQUEST_ATTR, flash);
            session.removeAttribute(SESSION_KEY);
        }
    }
}
