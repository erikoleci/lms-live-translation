package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.domain.TtsChunk;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.service.TranscriptService.SegmentSnapshot;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Spec 4.5 + 9 "TTS handling":
 * <ul>
 *   <li>generate only for languages (and voices) currently requested by connected, audio-enabled students,</li>
 *   <li>no pre-generation of every voice,</li>
 *   <li>final segments only (finals have priority over partials),</li>
 *   <li>audio is stored as a tts_chunk and announced with TTS_AUDIO_CHUNK_READY; each student's
 *       browser queues chunks in sequence order so audio never overlaps,</li>
 *   <li>spec 6.3: if every TTS provider fails, an ERROR tells clients to disable audio while captions continue.</li>
 * </ul>
 */
@ApplicationScoped
public class TtsOrchestrator {

    private static final Logger LOG = Logger.getLogger(TtsOrchestrator.class);

    @Inject
    ProviderRegistry providerRegistry;

    @Inject
    SessionBroadcastService broadcastService;

    @Inject
    ParticipantService participantService;

    @Inject
    ObjectStorageService storage;

    private record Audio(byte[] bytes, String mimeType) {}

    public void maybeSynthesize(SegmentSnapshot segment, UUID translationId, String language, String text) {
        Set<String> voices = participantService.requestedVoices(segment.sessionId(), language);
        if (voices.isEmpty()) return; // nobody listening in this language right now
        for (String voice : voices) {
            synthesizeOne(segment, translationId, language, voice, text);
        }
    }

    private void synthesizeOne(SegmentSnapshot segment, UUID translationId, String language, String voice, String text) {
        var chain = providerRegistry.ttsChain(segment.sessionId(), language);
        providerRegistry.execute(ProviderType.TTS, chain, segment.sessionId(), text.length(),
                        p -> p.synthesize(text, language, voice, "mp3").thenApply(b -> new Audio(b, p.mimeType())))
                .whenComplete((audio, error) -> {
                    if (error != null || audio == null) {
                        LOG.warnf("TTS failed for %s/%s: %s", language, voice, error == null ? "empty" : error.getMessage());
                        broadcastService.broadcastToSession(segment.sessionId(), new WsEvent(EventType.ERROR, Map.of(
                                "scope", "TTS",
                                "code", "TTS_UNAVAILABLE",
                                "language", language,
                                "voiceCode", voice,
                                "audioDisabled", true,
                                "message", "Translated audio unavailable for " + language + "; captions continue.")));
                        return;
                    }
                    store(segment, translationId, language, voice, audio);
                });
    }

    private void store(SegmentSnapshot segment, UUID translationId, String language, String voice, Audio audio) {
        try {
            String ext = audio.mimeType().contains("wav") ? "wav" : "mp3";
            String key = storage.put("tts/" + segment.sessionId(), ext, audio.bytes());
            UUID chunkId = QuarkusTransaction.requiringNew().call(() -> {
                TtsChunk chunk = new TtsChunk();
                chunk.translationSegmentId = translationId;
                chunk.language = language;
                chunk.voiceCode = voice;
                chunk.filePath = key;
                chunk.mimeType = audio.mimeType();
                chunk.sizeBytes = (long) audio.bytes().length;
                chunk.persist();
                return chunk.id;
            });
            Map<String, Object> p = new HashMap<>();
            p.put("chunkId", chunkId.toString());
            p.put("translationSegmentId", translationId.toString());
            p.put("transcriptSegmentId", segment.segmentId().toString());
            p.put("sequenceNo", segment.sequenceNo());
            p.put("language", language);
            p.put("voiceCode", voice);
            p.put("mimeType", audio.mimeType());
            p.put("url", "/api/sessions/" + segment.sessionId() + "/tts-chunks/" + chunkId);
            p.put("aiGenerated", true);
            broadcastService.broadcastToSession(segment.sessionId(), new WsEvent(EventType.TTS_AUDIO_CHUNK_READY, p));
        } catch (Exception e) {
            LOG.warnf("Could not store TTS chunk: %s", e.getMessage());
        }
    }
}
