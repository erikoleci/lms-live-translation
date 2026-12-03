package com.tili.livetranslation.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.security.WsTokenService.TokenClaims;
import com.tili.livetranslation.service.ParticipantService;
import com.tili.livetranslation.service.SessionService;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.websockets.next.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WS /ws/sessions/{sessionId}/student?token=...
 *
 * Caption/translation/TTS/status event feed (spec 6.2). Students connect with the join token
 * returned by POST .../participants; the teacher's live view connects with its own token
 * (GET .../ws-token) to watch the same feed.
 */
@WebSocket(path = "/ws/sessions/{sessionId}/student")
@ApplicationScoped
public class StudentSocket {

    @Inject
    ObjectMapper objectMapper;

    @Inject
    WsTokenService tokens;

    @Inject
    ParticipantService participantService;

    @Inject
    SessionService sessionService;

    private final ConnectionRegistry registry = new ConnectionRegistry();
    /** connection id -> participant id (students only) */
    private final Map<String, UUID> participants = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(WebSocketConnection connection) {
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        Optional<TokenClaims> claims = tokens.verifyFor(ConnectionRegistry.queryParam(connection, "token"),
                sessionId, Channel.STUDENT, Channel.TEACHER, Channel.ADMIN);
        if (claims.isEmpty()) {
            connection.close(new CloseReason(4401, "invalid or expired token")).subscribe().with(v -> {}, e -> {});
            return;
        }
        registry.add(sessionId, connection);
        if (claims.get().channel() == Channel.STUDENT) {
            UUID participantId = UUID.fromString(claims.get().subject());
            participants.put(connection.id(), participantId);
            participantService.setConnected(sessionId, participantId, true);
        }
        // initial snapshot so a (re)connecting client is immediately in sync
        LiveSession session = sessionService.getOrThrow(sessionId);
        Map<String, Object> payload = new HashMap<>(sessionService.statusPayload(session));
        payload.put("participantCount", participantService.connectedCount(sessionId));
        ConnectionRegistry.send(connection, ConnectionRegistry.toJson(
                new WsEvent(EventType.SESSION_STATUS_CHANGED, payload), objectMapper));
    }

    @OnClose
    public void onClose(WebSocketConnection connection) {
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        registry.remove(sessionId, connection);
        UUID participantId = participants.remove(connection.id());
        if (participantId != null) {
            participantService.setConnected(sessionId, participantId, false);
        }
    }

    @OnTextMessage
    public void onMessage(String message, WebSocketConnection connection) {
        // Inbound messages are client heartbeats only; nothing to do.
    }

    public void broadcast(UUID sessionId, WsEvent event) {
        registry.broadcast(sessionId, event, objectMapper);
    }

    public java.util.Set<UUID> sessionsWithListeners() {
        return registry.sessions();
    }

    public void closeAll(UUID sessionId) {
        for (WebSocketConnection c : registry.connections(sessionId)) {
            c.close(new CloseReason(4000, "session ended")).subscribe().with(v -> {}, e -> {});
        }
    }
}
