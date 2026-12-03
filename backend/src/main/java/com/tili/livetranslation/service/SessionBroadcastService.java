package com.tili.livetranslation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.websocket.AdminMonitorSocket;
import com.tili.livetranslation.websocket.StudentSocket;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.pubsub.PubSubCommands;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Central fan-out point for every realtime event (spec 6.2).
 *
 * Single node (default): pushes straight to the in-memory WebSocket connections.
 * Horizontally scaled (spec 5.2 "Redis for session pub/sub"): with {@code ZANA_REDIS_ENABLED=true}
 * every event is published to a Redis channel and each node delivers it to the connections it holds.
 */
@ApplicationScoped
public class SessionBroadcastService {

    private static final Logger LOG = Logger.getLogger(SessionBroadcastService.class);
    private static final String CHANNEL = "zana:session-events";

    @Inject
    StudentSocket studentSocket;

    @Inject
    AdminMonitorSocket adminMonitorSocket;

    @Inject
    ObjectMapper mapper;

    @Inject
    Instance<RedisDataSource> redis;

    @ConfigProperty(name = "zana.redis.enabled", defaultValue = "false")
    boolean redisEnabled;

    private volatile PubSubCommands<String> pubsub;

    void onStart(@Observes StartupEvent ev) {
        if (!redisEnabled) return;
        try {
            pubsub = redis.get().pubsub(String.class);
            pubsub.subscribe(CHANNEL, this::onRedisMessage);
            LOG.info("Realtime events distributed through Redis pub/sub");
        } catch (Exception e) {
            LOG.errorf("Redis pub/sub unavailable, falling back to single-node broadcast: %s", e.getMessage());
            pubsub = null;
        }
    }

    public void broadcastToSession(UUID sessionId, WsEvent event) {
        PubSubCommands<String> ps = pubsub;
        if (ps != null) {
            try {
                String json = mapper.writeValueAsString(Map.of("sessionId", sessionId.toString(), "event", event));
                ps.publish(CHANNEL, json);
                return;
            } catch (Exception e) {
                LOG.warnf("Redis publish failed, delivering locally: %s", e.getMessage());
            }
        }
        deliverLocally(sessionId, event);
    }

    private void onRedisMessage(String json) {
        try {
            JsonNode node = mapper.readTree(json);
            UUID sessionId = UUID.fromString(node.path("sessionId").asText());
            WsEvent event = mapper.treeToValue(node.path("event"), WsEvent.class);
            deliverLocally(sessionId, event);
        } catch (Exception e) {
            LOG.warnf("Bad Redis event: %s", e.getMessage());
        }
    }

    private void deliverLocally(UUID sessionId, WsEvent event) {
        studentSocket.broadcast(sessionId, event);
        adminMonitorSocket.broadcast(sessionId, event);
    }

    /** HEARTBEAT event (spec 6.2) so clients can detect a dead connection and reconnect. */
    @Scheduled(every = "15s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void heartbeat() {
        Set<UUID> sessions = new HashSet<>(studentSocket.sessionsWithListeners());
        sessions.addAll(adminMonitorSocket.sessionsWithListeners());
        WsEvent beat = new WsEvent(EventType.HEARTBEAT, Map.of("ts", Instant.now().toString()));
        for (UUID id : sessions) deliverLocally(id, beat);
    }
}
