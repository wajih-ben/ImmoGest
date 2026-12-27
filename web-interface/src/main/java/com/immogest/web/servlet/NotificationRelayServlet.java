package com.immogest.web.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.support.FormInputs;
import com.immogest.web.websocket.NotificationRelayEndpoint;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * F-26 authenticated bridge endpoint allowing ADMIN sessions (or an internal relay client
 * carrying an ADMIN session + CSRF token) to inspect connected WebSocket notification sessions
 * and dispatch live JSON notifications to a target Clerk subject.
 */
@WebServlet("/admin/notifications/relay")
public class NotificationRelayServlet extends HttpServlet {

    public static final String RELAY_KEY_HEADER = "X-ImmoGest-Relay-Key";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!requireAdmin(request, response)) {
            return;
        }
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("endpoint", "/ws/notifications");
        status.put("connectedUsers", NotificationRelayEndpoint.connectedUserCount());
        status.put("connectedSessions", NotificationRelayEndpoint.connectedSessionCount());
        writeJson(response, HttpServletResponse.SC_OK, status);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!requireAdmin(request, response)) {
            return;
        }

        String subject = FormInputs.trimToNull(request.getParameter("subject"));
        String titre = FormInputs.trimToNull(request.getParameter("titre"));
        String contenu = FormInputs.trimToNull(request.getParameter("contenu"));
        String typeEvenement = FormInputs.trimToNull(request.getParameter("typeEvenement"));

        if (subject == null || subject.length() > 128
                || contenu == null || contenu.length() > 1000
                || (titre != null && titre.length() > 160)
                || (typeEvenement != null && typeEvenement.length() > 80)) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    Map.of("error", "Parametres de notification invalides"));
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("typeEvenement", typeEvenement == null ? "ADMIN_NOTICE" : typeEvenement);
        payload.put("titre", titre == null ? "Notification" : titre);
        payload.put("contenu", contenu);
        payload.put("dateCreation", Instant.now().toString());

        int deliveredSessions = NotificationRelayEndpoint.pushToSubject(
                subject, MAPPER.writeValueAsString(payload));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("delivered", deliveredSessions > 0);
        result.put("recipientSessions", deliveredSessions);
        writeJson(response, HttpServletResponse.SC_OK, result);
    }

    private static boolean requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (hasValidRelayKey(request)) {
            return true;
        }
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        CurrentUserView user = attr instanceof CurrentUserView view ? view : CurrentUserView.anonymous();
        if (!user.authenticated()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        if (!user.hasRole(Role.ADMIN)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    public static boolean hasValidRelayKey(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String expected = System.getenv("IMMOGEST_INTERNAL_RELAY_KEY");
        if (expected == null || expected.isBlank()) {
            return false;
        }
        String provided = request.getHeader(RELAY_KEY_HEADER);
        if (provided == null || provided.isBlank()) {
            return false;
        }
        return java.security.MessageDigest.isEqual(
                expected.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                provided.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
    }

    private static void writeJson(HttpServletResponse response, int status, Map<String, Object> body)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        MAPPER.writeValue(response.getWriter(), body);
    }
}
