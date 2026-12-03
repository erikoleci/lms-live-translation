package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.concurrent.CompletionStage;

/**
 * Free, private STT through a local faster-whisper / whisper.cpp worker that exposes the
 * OpenAI-compatible transcription API (spec 4.6 "stt-worker"), e.g.
 * {@code docker run -p 8000:8000 fedirz/faster-whisper-server:latest-cpu}.
 */
@ApplicationScoped
public class WhisperLocalSttProvider extends AbstractSegmentingSttProvider {

    @ConfigProperty(name = "zana.provider.whisper-local.model", defaultValue = "Systran/faster-whisper-small")
    String model;

    @Override
    public String code() {
        return "WHISPER_LOCAL";
    }

    @Override
    protected boolean partialsEnabled() {
        return true;
    }

    @Override
    public CompletionStage<Transcription> transcribe(byte[] wav, String language, boolean autoDetect) {
        var cfg = configs.find(code(), ProviderType.STT).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "http://localhost:8000" : cfg.endpointUrl();
        return OpenAiCompatibleTranscription.call(base, null, model, wav, language, autoDetect, cfg.timeoutMs());
    }
}
