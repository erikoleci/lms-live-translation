package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.concurrent.CompletionStage;

/** OpenAI hosted transcription (spec 4.3). Requires OPENAI_API_KEY; finals only to limit cost. */
@ApplicationScoped
public class OpenAiWhisperSttProvider extends AbstractSegmentingSttProvider {

    @Inject
    CredentialsResolver credentials;

    @ConfigProperty(name = "zana.provider.openai.stt-model", defaultValue = "whisper-1")
    String model;

    @Override
    public String code() {
        return "OPENAI_WHISPER";
    }

    @Override
    protected boolean partialsEnabled() {
        return false;
    }

    @Override
    public CompletionStage<Transcription> transcribe(byte[] wav, String language, boolean autoDetect) {
        var cfg = configs.find(code(), ProviderType.STT).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "https://api.openai.com" : cfg.endpointUrl();
        return OpenAiCompatibleTranscription.call(base, credentials.requireApiKey(cfg.credentialsRef()), model,
                wav, language, autoDetect, cfg.timeoutMs());
    }
}
