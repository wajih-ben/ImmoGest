package com.immogest.web.websocket;

import com.immogest.web.security.CurrentUserView;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * F-26 authenticated WebSocket endpoint delivering live notifications (including RM-05 alerts)
 * to connected users without exposing anonymous channels.
 */
@ServerEndpoint(value = "/ws/notifications", configurator = AuthenticatedWsConfigurator.class)
public class NotificationRelayEndpoint {

    private static final Map<String, Set<Session>> USER_SESSIONS = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) throws IOException {
        CurrentUserView user = (CurrentUserView) config.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        if (user == null || !user.authenticated()) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
            return;
        }
        session.getUserProperties().put(AuthenticatedWsConfigurator.USER_PROP, user);
        USER_SESSIONS.computeIfAbsent(user.subject(), k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @OnClose
    public void onClose(Session session) {
        Object userObj = session.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        if (userObj instanceof CurrentUserView user && user.subject() != null) {
            Set<Session> sessions = USER_SESSIONS.get(user.subject());
            if (sessions != null) {
                sessions.remove(session);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable ignored) {
        onClose(session);
    }

    public static int pushToSubject(String subject, String jsonPayload) {
        if (subject == null || subject.isBlank() || jsonPayload == null) {
            return 0;
        }
        Set<Session> sessions = USER_SESSIONS.get(subject);
        if (sessions == null || sessions.isEmpty()) {
            return 0;
        }
        int delivered = 0;
        for (Session session : sessions) {
            if (session.isOpen()) {
                session.getAsyncRemote().sendText(jsonPayload);
                delivered++;
            }
        }
        return delivered;
    }

    public static int connectedUserCount() {
        return (int) USER_SESSIONS.values().stream()
                .filter(set -> set.stream().anyMatch(Session::isOpen))
                .count();
    }

    public static int connectedSessionCount() {
        return USER_SESSIONS.values().stream()
                .flatMap(Set::stream)
                .filter(Session::isOpen)
                .mapToInt(s -> 1)
                .sum();
    }
}
