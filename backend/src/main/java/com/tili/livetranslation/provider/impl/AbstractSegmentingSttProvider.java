package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.BatchTranscriber;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.provider.ProviderRegistry.Candidate;
import com.tili.livetranslation.provider.SpeechToTextProvider;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import com.tili.livetranslation.provider.support.Wav;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Turns a continuous 16 kHz PCM16 stream into utterances with a simple energy-based VAD,
 * then transcribes each utterance through an HTTP transcription API:
 * <ul>
 *   <li>partial transcripts every ~2 s while the teacher speaks (local/free providers only, to keep cost down),</li>
 *   <li>a final transcript after ~0.8 s of silence or 15 s of continuous speech,</li>
 *   <li>STT fallback (spec 6.3): if this provider fails on an utterance, the next STT provider is tried.</li>
 * </ul>
 */
public abstract class AbstractSegmentingSttProvider implements SpeechToTextProvider, BatchTranscriber {

    private static final Logger LOG = Logger.getLogger(AbstractSegmentingSttProvider.class);
    private static final long PREROLL_MS = 300;

    @Inject
    ProviderRegistry registry;

    @Inject
    ProviderConfigCache configs;

    @ConfigProperty(name = "zana.stt.vad-threshold", defaultValue = "0.012")
    double vadThreshold;

    @ConfigProperty(name = "zana.stt.end-of-utterance-silence-ms", defaultValue = "800")
    long endSilenceMs;

    @ConfigProperty(name = "zana.stt.max-utterance-ms", defaultValue = "15000")
    long maxUtteranceMs;

    @ConfigProperty(name = "zana.stt.partial-interval-ms", defaultValue = "2000")
    long partialIntervalMs;

    private final Map<String, Stream> streams = new ConcurrentHashMap<>();

    /** Whether to emit partial transcripts (costly on per-call billed APIs). */
    protected abstract boolean partialsEnabled();

    /**
     * Minimum utterance length before a pause may close it. Providers with a requests-per-minute quota
     * (e.g. Groq free tier: 20/min) raise this so short pauses don't burn one request each.
     */
    protected long minUtteranceMs() {
        return 0;
    }

    @Override
    public SttSessionRef startSession(SttSessionConfig config) {
        String id = code() + "-" + UUID.randomUUID();
        streams.put(id, new Stream(config));
        return new SttSessionRef(id);
    }

    @Override
    public void sendAudioChunk(SttSessionRef ref, byte[] chunk) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.accept(chunk);
    }

    @Override
    public void onPartialTranscript(SttSessionRef ref, Consumer<TranscriptEvent> callback) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.partialCallback = callback;
    }

    @Override
    public void onFinalTranscript(SttSessionRef ref, Consumer<TranscriptEvent> callback) {
        Stream s = streams.get(ref.providerSessionId());
        if (s != null) s.finalCallback = callback;
    }

    @Override
    public void closeSession(SttSessionRef ref) {
        Stream s = streams.remove(ref.providerSessionId());
        if (s != null) s.flush();
    }

    // ------------------------------------------------------------------

    private final class Stream {
        final SttSessionConfig config;
        final int sampleRate;
        final ByteArrayOutputStream current = new ByteArrayOutputStream();
        final ArrayDeque<byte[]> preroll = new ArrayDeque<>();
        final Set<String> finalized = ConcurrentHashMap.newKeySet();
        volatile Consumer<TranscriptEvent> partialCallback = e -> {};
        volatile Consumer<TranscriptEvent> finalCallback = e -> {};
        long streamMs;
        long prerollMs;
        boolean inSpeech;
        long utteranceStartMs;
        long voicedMs;
        long silenceMs;
        long lastPartialAtMs;
        volatile boolean partialInFlight;
        String utteranceId;

        Stream(SttSessionConfig config) {
            this.config = config;
            this.sampleRate = config.sampleRateHz() > 0 ? config.sampleRateHz() : 16000;
        }

        synchronized void accept(byte[] chunk) {
            long ms = Wav.durationMs(chunk.length, sampleRate);
            boolean voiced = Wav.rms(chunk) >= vadThreshold;
            if (!inSpeech) {
                if (voiced) {
                    inSpeech = true;
                    utteranceId = UUID.randomUUID().toString();
                    utteranceStartMs = Math.max(0, streamMs - prerollMs);
                    preroll.forEach(current::writeBytes);
                    preroll.clear();
                    prerollMs = 0;
                    current.writeBytes(chunk);
                    voicedMs = ms;
                    silenceMs = 0;
                    lastPartialAtMs = 0;
                } else {
                    preroll.addLast(chunk);
                    prerollMs += ms;
                    while (prerollMs > PREROLL_MS && preroll.size() > 1) {
                        prerollMs -= Wav.durationMs(preroll.removeFirst().length, sampleRate);
                    }
                }
            } else {
                current.writeBytes(chunk);
                if (voiced) {
                    voicedMs += ms;
                    silenceMs = 0;
                } else {
                    silenceMs += ms;
                }
                long duration = Wav.durationMs(current.size(), sampleRate);
                if ((silenceMs >= endSilenceMs && duration >= minUtteranceMs()) || duration >= maxUtteranceMs) {
                    finishUtterance();
                } else if (partialsEnabled() && !partialInFlight
                        && duration - lastPartialAtMs >= partialIntervalMs) {
                    lastPartialAtMs = duration;
                    emitPartial();
                }
            }
            streamMs += ms;
        }

        synchronized void flush() {
            if (inSpeech) finishUtterance();
        }

        private void emitPartial() {
            final String uid = utteranceId;
            final long start = utteranceStartMs;
            final byte[] wav = Wav.wrap(current.toByteArray(), sampleRate);
            final long end = start + Wav.durationMs(wav.length - 44, sampleRate);
            partialInFlight = true;
            transcribe(wav, config.sourceLanguage(), config.autoDetect()).whenComplete((t, err) -> {
                partialInFlight = false;
                if (err != null || t == null || t.text() == null || t.text().isBlank() || finalized.contains(uid)) return;
                partialCallback.accept(new TranscriptEvent(uid, t.text().trim(),
                        LanguageCodes.fromAny(t.language()), t.confidence(), start, end, false));
            });
        }

        private void finishUtterance() {
            final String uid = utteranceId;
            final long start = utteranceStartMs;
            final byte[] pcm = current.toByteArray();
            final long voiced = voicedMs;
            current.reset();
            inSpeech = false;
            silenceMs = 0;
            voicedMs = 0;
            finalized.add(uid);
            if (voiced < 250) return; // a click or cough, not speech
            final long durationMs = Wav.durationMs(pcm.length, sampleRate);
            final byte[] wav = Wav.wrap(pcm, sampleRate);
            transcribeWithFallback(wav, durationMs).whenComplete((t, err) -> {
                if (err != null) {
                    LOG.warnf("STT failed for utterance %s on all providers: %s", uid, err.getMessage());
                    return;
                }
                if (t == null || t.text() == null || t.text().isBlank()) return;
                finalCallback.accept(new TranscriptEvent(uid, t.text().trim(),
                        LanguageCodes.fromAny(t.language()), t.confidence(), start, start + durationMs, true));
            });
        }

        private java.util.concurrent.CompletableFuture<Transcription> transcribeWithFallback(byte[] wav, long durationMs) {
            List<Candidate<BatchTranscriber>> chain = new ArrayList<>();
            configs.find(code(), ProviderType.STT).ifPresent(self ->
                    chain.add(new Candidate<>(AbstractSegmentingSttProvider.this, self)));
            chain.addAll(registry.sttFallbacksAfter(code(), config.liveSessionId(), config.sourceLanguage()));
            return registry.execute(ProviderType.STT, chain, config.liveSessionId(), durationMs,
                    bt -> bt.transcribe(wav, config.sourceLanguage(), config.autoDetect()));
        }
    }
}
