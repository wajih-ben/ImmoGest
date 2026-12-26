package com.immogest.web.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.immogest.web.messaging.MessagingDtos.ResidenceMessageDto;
import com.immogest.web.messaging.MessagingJson;
import com.immogest.web.messaging.MessagingService;
import com.immogest.web.security.CurrentUserView;
import jakarta.inject.Inject;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * F-28 authenticated WebSocket endpoint for residence announcements and read receipts.
 */
@ServerEndpoint(value = "/ws/residences/{residenceId}", configurator = AuthenticatedWsConfigurator.class)
public class ResidenceFeedEndpoint {

    private static final Map<Long, Set<Session>> ROOMS = new ConcurrentHashMap<>();

    @Inject
    private MessagingService messagingService;

    public ResidenceFeedEndpoint() {
    }

    public ResidenceFeedEndpoint(MessagingService messagingService) {
        this.messagingService = messagingService;
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("residenceId") long residenceId)
            throws IOException {
        CurrentUserView user = (CurrentUserView) config.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        if (user == null || !user.authenticated()
                || !messagingService.hasResidenceAccess(user.subject(), user.role(), residenceId)) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
            return;
        }
        session.getUserProperties().put(AuthenticatedWsConfigurator.USER_PROP, user);
        session.getUserProperties().put("residenceId", residenceId);
        ROOMS.computeIfAbsent(residenceId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @OnMessage
    public void onMessage(Session session, String rawPayload) throws IOException {
        CurrentUserView user = (CurrentUserView) session.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        Long residenceId = (Long) session.getUserProperties().get("residenceId");
        if (user == null || !user.authenticated() || residenceId == null) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
            return;
        }
        try {
            JsonNode node = MessagingJson.parse(rawPayload);
            String type = node.path("type").asText("");
            if ("MESSAGE".equals(type)) {
                ResidenceMessageDto dto = messagingService.postResidenceMessage(
                        user.subject(), user.role(), residenceId,
                        node.path("titre").asText(""),
                        node.path("contenu").asText("")
                );
                broadcast(residenceId, MessagingJson.stringify(Map.of("type", "MESSAGE", "data", dto)));
            } else if ("ACK".equals(type)) {
                long messageId = node.path("messageId").asLong(0L);
                long count = messagingService.acknowledgeResidenceMessage(user.subject(), user.role(), messageId);
                broadcast(residenceId, MessagingJson.stringify(
                        Map.of("type", "ACK", "messageId", messageId, "nombreAccuses", count)
                ));
            }
        } catch (IllegalArgumentException | SecurityException ex) {
            session.getAsyncRemote().sendText(MessagingJson.stringify(
                    Map.of("type", "ERROR", "message", ex.getMessage())
            ));
        }
    }

    @OnClose
    public void onClose(Session session) {
        Object resObj = session.getUserProperties().get("residenceId");
        if (resObj instanceof Long resId) {
            Set<Session> peers = ROOMS.get(resId);
            if (peers != null) {
                peers.remove(session);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable ignored) {
        onClose(session);
    }

    public static void broadcast(long residenceId, String json) {
        Set<Session> peers = ROOMS.get(residenceId);
        if (peers == null) {
            return;
        }
        for (Session peer : peers) {
            if (peer.isOpen()) {
                peer.getAsyncRemote().sendText(json);
            }
        }
    }
}
