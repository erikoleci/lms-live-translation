package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.*;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns transcript_segment and the realtime rules of spec 9:
 * <ul>
 *   <li>backend assigns a monotonic sequence number per session (survives reconnects: seeded from the DB),</li>
 *   <li>partial segments are broadcast quickly; the final result <b>replaces</b> the partials of the same
 *       utterance (same row, same sequence number),</li>
 *   <li>every segment carries sequence number + timestamps,</li>
 *   <li>audio/text is only processed while the session is ACTIVE (spec 4.1 pause/resume).</li>
 * </ul>
 */
@ApplicationScoped
public class TranscriptService {

    private static final Logger LOG = Logger.getLogger(TranscriptService.class);
    private static final String DEFAULT_UTTERANCE = "_default";
    private static final long ACTIVITY_WRITE_INTERVAL_MS = 10_000;

    @Inject
    SessionBroadcastService broadcastService;

    @Inject
    TranslationOrchestrator translationOrchestrator;

    @Inject
    ParticipantService participantService;

    /** Immutable view of a stored segment, safe to hand to async translation/TTS code. */
    public record SegmentSnapshot(UUID sessionId, UUID segmentId, long sequenceNo, String sourceLanguage,
                                  String text, boolean isFinal, Float confidence, Long startOffsetMs,
                                  Long endOffsetMs, List<String> targetLanguages) {}

    private record OpenUtterance(UUID segmentId, long sequenceNo, String lastText) {}

    private static final class LiveState {
        long lastSequence = -1;
        final Map<String, OpenUtterance> open = new HashMap<>();
        long lastActivityWrite;
    }

    private final Map<UUID, LiveState> states = new ConcurrentHashMap<>();

    /**
     * Records a partial or final transcript result. {@code utteranceKey} groups the partials and the
     * final of one spoken utterance (browser STT result index / server VAD utterance id).
     *
     * @return the stored segment, or empty when the session is not accepting audio.
     */
    public Optional<SegmentSnapshot> recordSegment(UUID sessionId, String utteranceKey, String sourceLanguage,
                                                   String text, boolean isFinal, Float confidence,
                                                   Long startOffsetMs, Long endOffsetMs) {
        if (text == null || text.isBlank()) return Optional.empty();
        String key = utteranceKey == null || utteranceKey.isBlank() ? DEFAULT_UTTERANCE : utteranceKey;
        LiveState st = states.computeIfAbsent(sessionId, id -> new LiveState());

        SegmentSnapshot snapshot;
        synchronized (st) {
            OpenUtterance open = st.open.get(key);
            if (!isFinal && open != null && text.trim().equals(open.lastText())) {
                return Optional.empty(); // identical partial, nothing new to show
            }
            snapshot = QuarkusTransaction.requiringNew().call(() -> store(st, sessionId, key, sourceLanguage,
                    text.trim(), isFinal, confidence, startOffsetMs, endOffsetMs));
        }
        if (snapshot == null) return Optional.empty();

        broadcastService.broadcastToSession(sessionId, new WsEvent(
                isFinal ? EventType.TRANSCRIPT_FINAL : EventType.TRANSCRIPT_PARTIAL, toPayload(snapshot)));

        // Translate only into the languages connected students are actually reading right now, so a
        // teacher can leave targets open and every student still picks any language (and switches
        // anytime). The session's declared targets are added so an export still has them.
        Set<String> requested = participantService.requestedLanguages(sessionId);
        Set<String> targets = new java.util.LinkedHashSet<>(requested);
        if (isFinal) targets.addAll(snapshot.targetLanguages());
        for (String target : targets) {
            if (target.equalsIgnoreCase(snapshot.sourceLanguage())) continue; // no self-translation
            if (isFinal) {
                translationOrchestrator.translateFinal(snapshot, target);
            } else if (requested.contains(target)) {
                // partials only for languages someone is actually reading right now (cost/flicker control)
                translationOrchestrator.translatePartial(snapshot, target);
            }
        }
        return Optional.of(snapshot);
    }

    private SegmentSnapshot store(LiveState st, UUID sessionId, String key, String sourceLanguage, String text,
                                  boolean isFinal, Float confidence, Long startOffsetMs, Long endOffsetMs) {
        LiveSession session = LiveSession.findById(sessionId);
        if (session == null || session.status != SessionState.ACTIVE) {
            return null;
        }
        long nowOffset = session.startedAt == null ? 0 : Duration.between(session.startedAt, Instant.now()).toMillis();
        String lang = sourceLanguage == null || sourceLanguage.isBlank() ? session.sourceLanguage : sourceLanguage.toUpperCase();

        OpenUtterance open = st.open.get(key);
        TranscriptSegment seg = open == null ? null : TranscriptSegment.findById(open.segmentId());
        boolean isNew = seg == null;
        if (isNew) {
            if (st.lastSequence < 0) st.lastSequence = TranscriptSegment.maxSequence(sessionId);
            seg = new TranscriptSegment();
            seg.sessionId = sessionId;
            seg.sequenceNo = ++st.lastSequence;
            seg.startOffsetMs = startOffsetMs != null ? startOffsetMs : nowOffset;
        }
        seg.sourceLanguage = lang;
        seg.originalText = text;
        seg.isFinal = isFinal;
        seg.confidence = confidence;
        seg.endOffsetMs = endOffsetMs != null ? endOffsetMs : Math.max(nowOffset, seg.startOffsetMs);
        if (isNew) seg.persist();

        if (isFinal) st.open.remove(key);
        else st.open.put(key, new OpenUtterance(seg.id, seg.sequenceNo, text));

        long now = System.currentTimeMillis();
        if (now - st.lastActivityWrite > ACTIVITY_WRITE_INTERVAL_MS) {
            st.lastActivityWrite = now;
            LiveSession.update("lastActivityAt = ?1 where id = ?2", Instant.now(), sessionId);
        }
        return new SegmentSnapshot(sessionId, seg.id, seg.sequenceNo, seg.sourceLanguage, seg.originalText,
                seg.isFinal, seg.confidence, seg.startOffsetMs, seg.endOffsetMs, session.targetLanguageList());
    }

    /**
     * On PAUSE/END: turn any still-open partial into a final segment so it is translated and
     * exported; on END also drop the in-memory state (spec 3 "finalizes transcript").
     */
    void onStateChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) SessionStateChanged event) {
        if (event.current() == SessionState.ACTIVE) return;
        LiveState st = states.get(event.sessionId());
        if (st == null) return;
        List<SegmentSnapshot> finalized = new ArrayList<>();
        synchronized (st) {
            if (!st.open.isEmpty()) {
                List<UUID> ids = st.open.values().stream().map(OpenUtterance::segmentId).toList();
                st.open.clear();
                try {
                    finalized.addAll(QuarkusTransaction.requiringNew().call(() -> {
                        List<SegmentSnapshot> out = new ArrayList<>();
                        LiveSession session = LiveSession.findById(event.sessionId());
                        for (UUID id : ids) {
                            TranscriptSegment seg = TranscriptSegment.findById(id);
                            if (seg == null || seg.isFinal) continue;
                            seg.isFinal = true;
                            out.add(new SegmentSnapshot(seg.sessionId, seg.id, seg.sequenceNo, seg.sourceLanguage,
                                    seg.originalText, true, seg.confidence, seg.startOffsetMs, seg.endOffsetMs,
                                    session == null ? List.of() : session.targetLanguageList()));
                        }
                        return out;
                    }));
                } catch (Exception e) {
                    LOG.warnf("Could not finalize open segments of %s: %s", event.sessionId(), e.getMessage());
                }
            }
        }
        for (SegmentSnapshot s : finalized) {
            broadcastService.broadcastToSession(s.sessionId(), new WsEvent(EventType.TRANSCRIPT_FINAL, toPayload(s)));
            for (String target : s.targetLanguages()) {
                if (!target.equalsIgnoreCase(s.sourceLanguage())) translationOrchestrator.translateFinal(s, target);
            }
        }
        if (event.current() == SessionState.ENDED || event.current() == SessionState.EXPIRED
                || event.current() == SessionState.FAILED) {
            states.remove(event.sessionId());
        }
    }

    @Transactional
    public List<TranscriptSegment> listForSession(UUID sessionId, boolean requesterAllowed) {
        if (!requesterAllowed) {
            throw new ForbiddenException("Transcript access is not enabled for this session.");
        }
        return TranscriptSegment.findBySessionOrdered(sessionId);
    }

    public static Map<String, Object> toPayload(SegmentSnapshot s) {
        Map<String, Object> p = new HashMap<>();
        p.put("segmentId", s.segmentId().toString());
        p.put("sequenceNo", s.sequenceNo());
        p.put("sourceLanguage", s.sourceLanguage());
        p.put("text", s.text());
        p.put("isFinal", s.isFinal());
        p.put("confidence", s.confidence());
        p.put("startOffsetMs", s.startOffsetMs());
        p.put("endOffsetMs", s.endOffsetMs());
        p.put("timestamp", Instant.now().toString());
        return p;
    }
}
