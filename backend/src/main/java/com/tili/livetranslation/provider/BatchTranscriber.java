package com.tili.livetranslation.provider;

import java.util.concurrent.CompletionStage;

/** Transcribes one complete utterance (16 kHz PCM16 WAV). Used for STT fallback between providers. */
public interface BatchTranscriber {

    String code();

    CompletionStage<Transcription> transcribe(byte[] wav, String language, boolean autoDetect);

    record Transcription(String text, String language, Float confidence) {}
}
