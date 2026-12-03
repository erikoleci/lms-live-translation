package com.tili.livetranslation.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.TranscriptService;
import io.quarkus.websockets.next.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WS /ws/sessions/{sessionId}/teacher-text?token=...
 *
 * Free MVP STT path: the teacher's browser (Web Speech API) recognizes speech locally and sends
 * the text here; it then follows exactly the same transcript -> translation -> TTS -> broadcast
 * pipeline as server-side STT.
 *
 * Message: {"utteranceId":"r3-1","text":"...","isFinal":true,"sourceLanguage":"IT","confidence":0.9}
 */
@WebSocket(path = "/ws/sessions/{sessionId}/teacher-text")
@ApplicationScoped
public class TeacherTextSocket {

    private static final Logger LOG = Logger.getLogger(TeacherTextSocket.class);

    @Inject
    TranscriptService transcriptService;

    @Inject
    WsTokenService tokens;

    @Inject
    ObjectMapper mapper;

    private final Set<String> authorized = ConcurrentHashMap.newKeySet();

    @OnOpen
    public void onOpen(WebSocketConnection connection) {
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        if (tokens.verifyFor(ConnectionRegistry.queryParam(connection, "token"), sessionId, Channel.TEACHER).isEmpty()) {
            connection.close(new CloseReason(4401, "teacher token required")).subscribe().with(v -> {}, e -> {});
            return;
        }
        authorized.add(connection.id());
    }

    @OnTextMessage
    public void onMessage(String json, WebSocketConnection connection) {
        if (!authorized.contains(connection.id())) return;
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        try {
            JsonNode node = mapper.readTree(json);
            String text = node.path("text").asText("");
            if (text.isBlank()) return;
            transcriptService.recordSegment(sessionId,
                    node.hasNonNull("utteranceId") ? node.get("utteranceId").asText() : null,
                    node.hasNonNull("sourceLanguage") ? node.get("sourceLanguage").asText() : null,
                    text,
                    node.path("isFinal").asBoolean(false),
                    node.hasNonNull("confidence") && node.get("confidence").asDouble() > 0
                            ? (float) node.get("confidence").asDouble() : null,
                    null, null);
        } catch (Exception e) {
            LOG.debugf("Ignoring malformed teacher-text message: %s", e.getMessage());
        }
    }

    @OnClose
    public void onClose(WebSocketConnection connection) {
        authorized.remove(connection.id());
    }
}
