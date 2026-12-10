package com.tili.livetranslation.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.SessionState;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.provider.ProviderRegistry.Candidate;
import com.tili.livetranslation.provider.SpeechToTextProvider;
import com.tili.livetranslation.provider.SpeechToTextProvider.SttSessionConfig;
import com.tili.livetranslation.provider.SpeechToTextProvider.SttSessionRef;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.AdminSettingsService;
import com.tili.livetranslation.service.RecordingService;
import com.tili.livetranslation.service.SessionService;
import com.tili.livetranslation.service.SessionStateChanged;
import com.tili.livetranslation.service.TranscriptService;
import io.quarkus.websockets.next.*;
import io.vertx.core.buffer.Buffer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WS /ws/sessions/{sessionId}/teacher-audio?token=...
 *
 * Receives 16 kHz PCM16 mono chunks (100-500 ms, spec 9) from the teacher's browser.
 * Per connection it:
 * <ul>
 *   <li>records the audio server-side when the session has recording enabled (spec 4.2),</li>
 *   <li>forwards it to the active server STT provider, if one is enabled (spec 4.3); otherwise the
 *       browser's own speech recognition sends text via /teacher-text (free MVP path),</li>
 *   <li>drops audio while the session is PAUSED and closes on END (spec 4.1).</li>
 * </ul>
 */
@WebSocket(path = "/ws/sessions/{sessionId}/teacher-audio")
@ApplicationScoped
public class TeacherAudioSocket {

    private static final Logger LOG = Logger.getLogger(TeacherAudioSocket.class);
    private static final int SAMPLE_RATE = 16000;

    @Inject
    WsTokenService tokens;

    @Inject
    ProviderRegistry providerRegistry;

    @Inject
    TranscriptService transcriptService;

    @Inject
    SessionService sessionService;

    @Inject
    RecordingService recordingService;

    @Inject
    AdminSettingsService settings;

    @Inject
    ObjectMapper mapper;

    private static final class Pipeline {
        final UUID sessionId;
        final WebSocketConnection connection;
        final boolean record;
        final String sourceLanguage;
        final boolean autoDetect;
        volatile SessionState status;
        volatile SpeechToTextProvider stt;
        volatile SttSessionRef sttRef;

        Pipeline(UUID sessionId, WebSocketConnection connection, boolean record, String sourceLanguage,
                 boolean autoDetect, SessionState status) {
            this.sessionId = sessionId;
            this.connection = connection;
            this.record = record;
            this.sourceLanguage = sourceLanguage;
            this.autoDetect = autoDetect;
            this.status = status;
        }
    }

    private final Map<String, Pipeline> pipelines = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(WebSocketConnection connection) {
        UUID sessionId = UUID.fromString(connection.pathParam("sessionId"));
        if (tokens.verifyFor(ConnectionRegistry.queryParam(connection, "token"), sessionId, Channel.TEACHER).isEmpty()) {
            connection.close(new CloseReason(4401, "teacher token required")).subscribe().with(v -> {}, e -> {});
            return;
        }
        LiveSession session = sessionService.getOrThrow(sessionId);
        if (session.isTerminal()) {
            connection.close(new CloseReason(4000, "session " + session.status)).subscribe().with(v -> {}, e -> {});
            return;
        }
        Pipeline p = new Pipeline(sessionId, connection, session.recordingEnabled && settings.allowRecording(),
                session.sourceLanguage, session.autoDetectSource, session.status);
        pipelines.put(connection.id(), p);
        if (p.status == SessionState.ACTIVE) startStt(p);
        ConnectionRegistry.send(connection, json(Map.of("event", "PIPELINE_READY", "payload", Map.of(
                "serverStt", p.stt != null,
                "recording", p.record,
                "sampleRate", SAMPLE_RATE))));
    }

    @OnBinaryMessage
    public void onAudioChunk(Buffer chunk, WebSocketConnection connection) {
        Pipeline p = pipelines.get(connection.id());
        if (p == null || p.status != SessionState.ACTIVE) return; // paused: audio is not processed
        byte[] bytes = chunk.getBytes();
        if (p.record) recordingService.append(p.sessionId, bytes);
        SpeechToTextProvider stt = p.stt;
        if (stt != null) stt.sendAudioChunk(p.sttRef, bytes);
    }

    @OnTextMessage
    public void onControl(String message, WebSocketConnection connection) {
        // client keep-alive pings; nothing to do
    }

    @OnClose
    public void onClose(WebSocketConnection connection) {
        Pipeline p = pipelines.remove(connection.id());
        if (p == null) return;
        stopStt(p);
        if (p.record) recordingService.finish(p.sessionId, SAMPLE_RATE);
    }

    /** Pause stops STT (flushing the current utterance); resume restarts it; end closes the stream. */
    void onStateChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) SessionStateChanged event) {
        for (Pipeline p : pipelines.values()) {
            if (!p.sessionId.equals(event.sessionId())) continue;
            p.status = event.current();
            switch (event.current()) {
                case ACTIVE -> startStt(p);
                case PAUSED -> stopStt(p);
                case ENDED, EXPIRED, FAILED -> p.connection.close(new CloseReason(4000, "session " + event.current()))
                        .subscribe().with(v -> {}, e -> {});
                default -> { }
            }
        }
    }

    private void startStt(Pipeline p) {
        if (p.stt != null) return;
        List<Candidate<SpeechToTextProvider>> chain = providerRegistry.sttChain(p.sessionId, p.sourceLanguage);
        if (chain.isEmpty()) return; // browser STT (teacher-text) is used instead
        // Try providers in priority order; if the first (e.g. a streaming provider) cannot open, fall back.
        for (Candidate<SpeechToTextProvider> candidate : chain) {
            SpeechToTextProvider stt = candidate.provider();
            try {
                SttSessionRef ref = stt.startSession(new SttSessionConfig(p.sessionId, p.sourceLanguage, p.autoDetect,
                        "PCM16", SAMPLE_RATE));
                stt.onPartialTranscript(ref, e -> record(p, e));
                stt.onFinalTranscript(ref, e -> record(p, e));
                p.sttRef = ref;
                p.stt = stt;
                LOG.infof("STT provider %s started for session %s", stt.code(), p.sessionId);
                return;
            } catch (Exception e) {
                LOG.warnf("Could not start STT %s: %s - trying next", stt.code(), e.getMessage());
            }
        }
    }

    private void stopStt(Pipeline p) {
        SpeechToTextProvider stt = p.stt;
        SttSessionRef ref = p.sttRef;
        p.stt = null;
        p.sttRef = null;
        if (stt != null && ref != null) {
            try {
                stt.closeSession(ref);
            } catch (Exception e) {
                LOG.debugf("STT close failed: %s", e.getMessage());
            }
        }
    }

    private void record(Pipeline p, SpeechToTextProvider.TranscriptEvent e) {
        try {
            String lang = p.autoDetect && e.detectedLanguage() != null ? e.detectedLanguage() : p.sourceLanguage;
            transcriptService.recordSegment(p.sessionId, e.utteranceId(), lang, e.text(), e.isFinal(),
                    e.confidence(), e.startOffsetMs(), e.endOffsetMs());
        } catch (Exception ex) {
            LOG.warnf("Could not record transcript: %s", ex.getMessage());
        }
    }

    private String json(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
        }
    }
}
