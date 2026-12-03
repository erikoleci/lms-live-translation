package com.tili.livetranslation.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.service.TranscriptService.SegmentSnapshot;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.*;

/**
 * Spec 4.4 + 9 "Translation handling":
 * <ul>
 *   <li>partial text: translate with debounce, never after the final for the same segment (no flicker),</li>
 *   <li>final text: always translate again and persist (re-translation when STT final differs from partial),</li>
 *   <li>identical source text + language pair is cached to reduce cost,</li>
 *   <li>provider fallback through {@link ProviderRegistry} (primary fails -> fallback).</li>
 * </ul>
 */
@ApplicationScoped
public class TranslationOrchestrator {

    private static final Logger LOG = Logger.getLogger(TranslationOrchestrator.class);
    private static final long PARTIAL_DEBOUNCE_MS = 400;

    @Inject
    ProviderRegistry providerRegistry;

    @Inject
    SessionBroadcastService broadcastService;

    @Inject
    TtsOrchestrator ttsOrchestrator;

    private final ScheduledExecutorService debounceExecutor = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "translation-debounce");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, ScheduledFuture<?>> pendingPartials = new ConcurrentHashMap<>();
    /** latest partial text requested per segment+language, used to drop stale responses */
    private final Map<String, String> latestPartialText = new ConcurrentHashMap<>();

    private final Cache<String, String> translationCache = Caffeine.newBuilder()
            .maximumSize(5_000).expireAfterWrite(Duration.ofMinutes(30)).build();
    private final Cache<String, Boolean> finalSent = Caffeine.newBuilder()
            .maximumSize(50_000).expireAfterWrite(Duration.ofMinutes(30)).build();

    public void translatePartial(SegmentSnapshot segment, String targetLang) {
        String key = segment.segmentId() + ":" + targetLang;
        if (finalSent.getIfPresent(key) != null) return;
        latestPartialText.put(key, segment.text());
        ScheduledFuture<?> previous = pendingPartials.put(key, debounceExecutor.schedule(() -> {
            pendingPartials.remove(key);
            translate(segment, targetLang).whenComplete((text, error) -> {
                if (error != null || text == null) return; // partial failures are silent; the final will retry
                if (finalSent.getIfPresent(key) != null) return;
                if (!Objects.equals(latestPartialText.get(key), segment.text())) return; // stale
                broadcastService.broadcastToSession(segment.sessionId(), new WsEvent(EventType.TRANSLATION_PARTIAL,
                        payload(null, segment, targetLang, text, false)));
            });
        }, PARTIAL_DEBOUNCE_MS, TimeUnit.MILLISECONDS));
        if (previous != null) previous.cancel(false);
    }

    public void translateFinal(SegmentSnapshot segment, String targetLang) {
        String key = segment.segmentId() + ":" + targetLang;
        ScheduledFuture<?> pending = pendingPartials.remove(key);
        if (pending != null) pending.cancel(false);
        latestPartialText.remove(key);

        translate(segment, targetLang).whenComplete((text, error) -> {
            if (error != null || text == null) {
                LOG.warnf("Final translation %s -> %s failed: %s", segment.sourceLanguage(), targetLang,
                        error == null ? "empty" : error.getMessage());
                broadcastService.broadcastToSession(segment.sessionId(), new WsEvent(EventType.ERROR, Map.of(
                        "scope", "TRANSLATION",
                        "code", "TRANSLATION_UNAVAILABLE",
                        "targetLanguage", targetLang,
                        "transcriptSegmentId", segment.segmentId().toString(),
                        "message", "Translation temporarily unavailable for " + targetLang)));
                return;
            }
            finalSent.put(key, Boolean.TRUE);
            UUID translationId = persistFinal(segment, targetLang, text);
            if (translationId == null) return; // segment deleted meanwhile
            broadcastService.broadcastToSession(segment.sessionId(), new WsEvent(EventType.TRANSLATION_FINAL,
                    payload(translationId, segment, targetLang, text, true)));
            ttsOrchestrator.maybeSynthesize(segment, translationId, targetLang, text);
        });
    }

    private CompletableFuture<String> translate(SegmentSnapshot segment, String targetLang) {
        String cacheKey = segment.sourceLanguage() + "|" + targetLang + "|" + segment.text();
        String cached = translationCache.getIfPresent(cacheKey);
        if (cached != null) return CompletableFuture.completedFuture(cached);
        var chain = providerRegistry.translationChain(segment.sessionId(), targetLang);
        return providerRegistry.execute(ProviderType.TRANSLATION, chain, segment.sessionId(),
                        segment.text().length(),
                        p -> p.translate(segment.text(), segment.sourceLanguage(), targetLang, Map.of()))
                .thenApply(text -> {
                    translationCache.put(cacheKey, text);
                    return text;
                });
    }

    private UUID persistFinal(SegmentSnapshot segment, String targetLang, String text) {
        try {
            return QuarkusTransaction.requiringNew().call(() -> {
                if (TranscriptSegment.findById(segment.segmentId()) == null) return null;
                TranslationSegment t = TranslationSegment.findFor(segment.segmentId(), targetLang);
                if (t == null) {
                    t = new TranslationSegment();
                    t.transcriptSegmentId = segment.segmentId();
                    t.targetLanguage = targetLang;
                    t.translatedText = text;
                    t.isFinal = true;
                    t.persist();
                } else {
                    t.translatedText = text;
                    t.isFinal = true;
                }
                return t.id;
            });
        } catch (Exception e) {
            LOG.warnf("Could not persist translation: %s", e.getMessage());
            return null;
        }
    }

    private static Map<String, Object> payload(UUID translationId, SegmentSnapshot segment, String targetLang,
                                               String text, boolean isFinal) {
        Map<String, Object> p = new HashMap<>();
        if (translationId != null) p.put("translationId", translationId.toString());
        p.put("transcriptSegmentId", segment.segmentId().toString());
        p.put("sequenceNo", segment.sequenceNo());
        p.put("sourceLanguage", segment.sourceLanguage());
        p.put("targetLanguage", targetLang);
        p.put("text", text);
        p.put("isFinal", isFinal);
        return p;
    }

    @PreDestroy
    void shutdown() {
        debounceExecutor.shutdownNow();
    }
}
