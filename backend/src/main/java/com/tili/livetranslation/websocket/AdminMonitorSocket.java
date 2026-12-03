package com.tili.livetranslation.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.ParticipantService;
import com.tili.livetranslation.service.SessionService;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.websockets.next.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * WS /ws/admin/live-sessions/{sessionId}?token=...
 *
 * Read-only monitoring channel for admins (spec 6.2): mirrors every student event plus provider
 * errors, so ops staff can watch a session live without joining as a participant.
 */
@WebSocket(path = "/ws/admin/live-sessions/{sessionId}")
@ApplicationScoped
public class AdminMonitorSocket {

    @Inject
    ObjectMapper objectMapper;

    @Inject
    WsTokenService tokens;

    @Inject
    SessionService sessionService;

    @Inject
    ParticipantService participantService;

    private final ConnectionRegistry registry = new ConnectionRegistry();

    @OnOpen
    public void onOpen(WebSocketConnection connection) {
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        if (tokens.verifyFor(ConnectionRegistry.queryParam(connection, "token"), sessionId, Channel.ADMIN).isEmpty()) {
            connection.close(new CloseReason(4401, "admin token required")).subscribe().with(v -> {}, e -> {});
            return;
        }
        registry.add(sessionId, connection);
        LiveSession session = sessionService.getOrThrow(sessionId);
        Map<String, Object> payload = new HashMap<>(sessionService.statusPayload(session));
        payload.put("participantCount", participantService.connectedCount(sessionId));
        ConnectionRegistry.send(connection, ConnectionRegistry.toJson(
                new WsEvent(EventType.SESSION_STATUS_CHANGED, payload), objectMapper));
    }

    @OnClose
    public void onClose(WebSocketConnection connection) {
        registry.remove(UUID.fromString(connection.pathParam("sessionId")), connection);
    }

    @OnTextMessage
    public void onMessage(String message, WebSocketConnection connection) {
        // read-only channel
    }

    public void broadcast(UUID sessionId, WsEvent event) {
        registry.broadcast(sessionId, event, objectMapper);
    }

    public java.util.Set<UUID> sessionsWithListeners() {
        return registry.sessions();
    }
}
