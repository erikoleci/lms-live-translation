package com.tili.livetranslation.provider.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.SpeechToTextProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.net.URI;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * True real-time streaming STT via Deepgram's WebSocket API (nova-3). Unlike the batch providers,
 * audio is piped straight to Deepgram and tokens come back continuously, which gives the live,
 * word-by-word feel and lets Deepgram's endpointing split sentences naturally (spec 4.3, 9).
 *
 * Interim results -> partial transcript; is_final results -> final transcript. One Deepgram
 * WebSocket is opened per teacher audio stream. Requires DEEPGRAM_API_KEY.
 */
@ApplicationScoped
public class DeepgramStreamingSttProvider implements SpeechToTextProvider {

    private static final Logger LOG = Logger.getLogger(DeepgramStreamingSttProvider.class);

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @ConfigProperty(name = "zana.provider.deepgram.model", defaultValue = "nova-3")
    String model;

    @ConfigProperty(name = "zana.provider.deepgram.endpointing-ms", defaultValue = "300")
    int endpointingMs;

    private final ScheduledExecutorService keepAlives = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "deepgram-keepalive");
        t.setDaemon(true);
        return t;
    });
    private final ConcurrentMap<String, Stream> streams = new ConcurrentHashMap<>();

    @Override
    public String code() {
        return "DEEPGRAM";
    }

    @Override
    public SttSessionRef startSession(SttSessionConfig config) {
        var cfg = configs.find(code(), ProviderType.STT).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank()
                ? "wss://api.deepgram.com" : cfg.endpointUrl().replaceFirst("^http", "ws");
        String lang = config.autoDetect() ? "multi" : LanguageCodes.iso(config.sourceLanguage());
        String url = base + "/v1/listen"
                + "?model=" + model
                + "&language=" + lang
                + "&encoding=linear16&sample_rate=" + config.sampleRateHz() + "&channels=1"
                + "&punctuate=true&smart_format=true&interim_results=true"
                + "&endpointing=" + endpointingMs;

        String id = code() + "-" + UUID.randomUUID();
        Stream stream = new Stream(config);
        streams.put(id, stream);
        try {
            WebSocket ws = Http.CLIENT.newWebSocketBuilder()
                    .header("Authorization", "Token " + credentials.requireApiKey(cfg.credentialsRef()))
                    .buildAsync(URI.create(url), stream.listener)
                    .get(6, TimeUnit.SECONDS);
            stream.attach(ws);
            stream.keepAlive = keepAlives.scheduleAtFixedRate(stream::sendKeepAlive, 5, 5, TimeUnit.SECONDS);
        } catch (Exception e) {
            streams.remove(id);
            throw new IllegalStateException("Deepgram connection failed: " + e.getMessage(), e);
        }
        return new SttSessionRef(id);
    }

    @Override
    public void sendAudioChunk(SttSessionRef ref, byte[] chunk) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.send(chunk);
    }

    @Override
    public void onPartialTranscript(SttSessionRef ref, Consumer<TranscriptEvent> callback) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.onPartial = callback;
    }

    @Override
    public void onFinalTranscript(SttSessionRef ref, Consumer<TranscriptEvent> callback) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.onFinal = callback;
    }

    @Override
    public void closeSession(SttSessionRef ref) {
        Stream s = streams.remove(ref.providerSessionId());
        if (s != null) s.close();
    }

    @PreDestroy
    void shutdown() {
        keepAlives.shutdownNow();
        streams.values().forEach(Stream::close);
        streams.clear();
    }

    // ------------------------------------------------------------------

    private final class Stream {
        final SttSessionConfig config;
        final WebSocket.Listener listener = new Listener();
        final StringBuilder textBuffer = new StringBuilder();
        volatile WebSocket ws;
        volatile Consumer<TranscriptEvent> onPartial = e -> {};
        volatile Consumer<TranscriptEvent> onFinal = e -> {};
        volatile ScheduledFuture<?> keepAlive;
        volatile String pendingId = UUID.randomUUID().toString();
        volatile boolean closing;

        Stream(SttSessionConfig config) {
            this.config = config;
        }

        void attach(WebSocket ws) {
            this.ws = ws;
            ws.request(1);
        }

        void send(byte[] chunk) {
            WebSocket w = ws;
            if (w != null && !closing) {
                w.sendBinary(ByteBuffer.wrap(chunk), true);
            }
        }

        void sendKeepAlive() {
            WebSocket w = ws;
            if (w != null && !closing) {
                w.sendText("{\"type\":\"KeepAlive\"}", true);
            }
        }

        void close() {
            closing = true;
            if (keepAlive != null) keepAlive.cancel(false);
            WebSocket w = ws;
            if (w != null) {
                try {
                    w.sendText("{\"type\":\"CloseStream\"}", true);
                    w.sendClose(WebSocket.NORMAL_CLOSURE, "done");
                } catch (Exception ignored) {
                    // already closed
                }
            }
        }

        void handle(JsonNode root) {
            String type = root.path("type").asText("Results");
            if (!"Results".equals(type)) return;
            JsonNode alt = root.path("channel").path("alternatives").path(0);
            String text = alt.path("transcript").asText("").trim();
            if (text.isEmpty()) return;
            boolean isFinal = root.path("is_final").asBoolean(false);
            Float confidence = alt.hasNonNull("confidence") ? (float) alt.get("confidence").asDouble() : null;
            long startMs = Math.round(root.path("start").asDouble(0) * 1000);
            long endMs = startMs + Math.round(root.path("duration").asDouble(0) * 1000);
            String detected = root.path("channel").path("detected_language").asText(
                    config.autoDetect() ? null : config.sourceLanguage());
            String lang = config.autoDetect() ? LanguageCodes.fromAny(detected) : config.sourceLanguage();

            String id = pendingId;
            TranscriptEvent event = new TranscriptEvent(id, text, lang, confidence, startMs, endMs, isFinal);
            if (isFinal) {
                pendingId = UUID.randomUUID().toString();
                onFinal.accept(event);
            } else {
                onPartial.accept(event);
            }
        }

        private final class Listener implements WebSocket.Listener {
            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                textBuffer.append(data);
                if (last) {
                    String json = textBuffer.toString();
                    textBuffer.setLength(0);
                    try {
                        handle(Http.JSON.readTree(json));
                    } catch (Exception e) {
                        LOG.debugf("Bad Deepgram message: %s", e.getMessage());
                    }
                }
                webSocket.request(1);
                return null;
            }

            @Override
            public void onError(WebSocket webSocket, Throwable error) {
                LOG.warnf("Deepgram stream error: %s", error.getMessage());
            }

            @Override
            public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                return null;
            }
        }
    }
}
