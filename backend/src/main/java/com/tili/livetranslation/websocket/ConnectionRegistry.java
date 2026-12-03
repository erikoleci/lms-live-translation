package com.tili.livetranslation.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.websockets.next.WebSocketConnection;
import org.jboss.logging.Logger;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Connections per session for one channel. Actual WebSocketConnection objects are captured in
 * onOpen (while the WS context is valid) because broadcasts are triggered from REST, scheduler
 * and provider-callback threads that have no WebSocket context.
 */
public class ConnectionRegistry {

    private static final Logger LOG = Logger.getLogger(ConnectionRegistry.class);

    private final Map<UUID, Set<WebSocketConnection>> bySession = new ConcurrentHashMap<>();

    public void add(UUID sessionId, WebSocketConnection connection) {
        bySession.computeIfAbsent(sessionId, id -> new CopyOnWriteArraySet<>()).add(connection);
    }

    public void remove(UUID sessionId, WebSocketConnection connection) {
        Set<WebSocketConnection> conns = bySession.get(sessionId);
        if (conns != null) {
            conns.remove(connection);
            bySession.computeIfPresent(sessionId, (id, remaining) -> remaining.isEmpty() ? null : remaining);
        }
    }

    public Set<UUID> sessions() {
        return bySession.keySet();
    }

    public Set<WebSocketConnection> connections(UUID sessionId) {
        return bySession.getOrDefault(sessionId, Set.of());
    }

    public void broadcast(UUID sessionId, WsEvent event, ObjectMapper mapper) {
        Set<WebSocketConnection> conns = bySession.get(sessionId);
        if (conns == null || conns.isEmpty()) return;
        String json = toJson(event, mapper);
        for (WebSocketConnection c : conns) {
            send(c, json);
        }
    }

    public static void send(WebSocketConnection c, String json) {
        if (!c.isOpen()) return;
        // non-blocking: a slow student device must never stall the caption pipeline
        c.sendText(json).subscribe().with(v -> {}, err -> LOG.debugf("WS send failed: %s", err.getMessage()));
    }

    public static String toJson(WsEvent event, ObjectMapper mapper) {
        try {
            return mapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize WebSocket event", e);
        }
    }

    public static String queryParam(WebSocketConnection connection, String name) {
        String query = connection.handshakeRequest().query();
        if (query == null || query.isEmpty()) return null;
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            String key = eq < 0 ? part : part.substring(0, eq);
            if (key.equals(name)) {
                return eq < 0 ? "" : java.net.URLDecoder.decode(part.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
