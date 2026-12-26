package com.immogest.web.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.immogest.web.messaging.MessagingDtos.ChatMessageDto;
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
 * F-29 authenticated WebSocket endpoint for tenant-manager lease chat.
 */
@ServerEndpoint(value = "/ws/chat/{bailId}", configurator = AuthenticatedWsConfigurator.class)
public class LeaseChatEndpoint {

    private static final Map<Long, Set<Session>> CHATS = new ConcurrentHashMap<>();

    @Inject
    private MessagingService messagingService;

    public LeaseChatEndpoint() {
    }

    public LeaseChatEndpoint(MessagingService messagingService) {
        this.messagingService = messagingService;
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("bailId") long bailId)
            throws IOException {
        CurrentUserView user = (CurrentUserView) config.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        if (user == null || !user.authenticated()
                || !messagingService.hasLeaseChatAccess(user.subject(), user.role(), bailId)) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
            return;
        }
        session.getUserProperties().put(AuthenticatedWsConfigurator.USER_PROP, user);
        session.getUserProperties().put("bailId", bailId);
        CHATS.computeIfAbsent(bailId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @OnMessage
    public void onMessage(Session session, String rawPayload) throws IOException {
        CurrentUserView user = (CurrentUserView) session.getUserProperties().get(AuthenticatedWsConfigurator.USER_PROP);
        Long bailId = (Long) session.getUserProperties().get("bailId");
        if (user == null || !user.authenticated() || bailId == null) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
            return;
        }
        try {
            JsonNode node = MessagingJson.parse(rawPayload);
            ChatMessageDto saved = messagingService.sendChatMessage(
                    user.subject(), user.role(), bailId, node.path("contenu").asText("")
            );
            broadcast(bailId, MessagingJson.stringify(Map.of("type", "CHAT", "data", saved)));
        } catch (IllegalArgumentException | SecurityException ex) {
            session.getAsyncRemote().sendText(MessagingJson.stringify(
                    Map.of("type", "ERROR", "message", ex.getMessage())
            ));
        }
    }

    @OnClose
    public void onClose(Session session) {
        Object bailObj = session.getUserProperties().get("bailId");
        if (bailObj instanceof Long bailId) {
            Set<Session> peers = CHATS.get(bailId);
            if (peers != null) {
                peers.remove(session);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable ignored) {
        onClose(session);
    }

    public static void broadcast(long bailId, String json) {
        Set<Session> peers = CHATS.get(bailId);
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
