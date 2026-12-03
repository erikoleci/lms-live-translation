package com.tili.livetranslation.provider;

import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

/**
 * Abstraction over any TTS vendor (OpenAI TTS, Azure Neural TTS, AWS Polly,
 * Google TTS, or a local Piper/Coqui worker) — spec 6.3.
 */
public interface TextToSpeechProvider {

    String code();

    /** Synthesizes the full audio for a segment and returns the encoded bytes. */
    CompletionStage<byte[]> synthesize(String text, String language, String voice, String format);

    /**
     * Streams audio chunks as they become available. Default implementation emits the
     * whole synthesized clip as one chunk; vendors with true streaming can override.
     */
    default Flow.Publisher<byte[]> stream(String text, String language, String voice) {
        SubmissionPublisher<byte[]> publisher = new SubmissionPublisher<>();
        synthesize(text, language, voice, "mp3").whenComplete((bytes, err) -> {
            if (err != null) publisher.closeExceptionally(err);
            else {
                publisher.submit(bytes);
                publisher.close();
            }
        });
        return publisher;
    }

    /** MIME type of the bytes returned by {@link #synthesize}. */
    default String mimeType() {
        return "audio/mpeg";
    }
}
