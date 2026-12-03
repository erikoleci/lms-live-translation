package com.tili.livetranslation.provider;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Abstraction over any STT vendor (OpenAI, Azure Speech, AWS Transcribe,
 * Google STT, or a local whisper.cpp/faster-whisper worker) — spec 6.3.
 *
 * One provider-side session is opened per teacher audio stream.
 */
public interface SpeechToTextProvider {

    /** Unique code matching provider_config.provider_code, e.g. "WHISPER_LOCAL". */
    String code();

    SttSessionRef startSession(SttSessionConfig config);

    /** Forward one small audio chunk (100-500 ms, spec 9). */
    void sendAudioChunk(SttSessionRef sessionRef, byte[] chunk);

    void onPartialTranscript(SttSessionRef sessionRef, Consumer<TranscriptEvent> callback);

    void onFinalTranscript(SttSessionRef sessionRef, Consumer<TranscriptEvent> callback);

    /** Flushes any buffered speech as a final segment and releases provider resources. */
    void closeSession(SttSessionRef sessionRef);

    record SttSessionConfig(
            UUID liveSessionId,
            String sourceLanguage, // ignored when autoDetect = true
            boolean autoDetect,
            String audioFormat,    // "PCM16" (16-bit little-endian mono)
            int sampleRateHz
    ) {}

    record SttSessionRef(String providerSessionId) {}

    record TranscriptEvent(
            String utteranceId,
            String text,
            String detectedLanguage,
            Float confidence,
            long startOffsetMs,
            long endOffsetMs,
            boolean isFinal
    ) {}
}
