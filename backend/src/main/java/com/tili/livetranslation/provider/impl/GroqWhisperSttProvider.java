package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.concurrent.CompletionStage;

/**
 * Free server-side STT through Groq's OpenAI-compatible Whisper API (whisper-large-v3, free tier
 * without credit card). Requires GROQ_API_KEY.
 *
 * Free-tier quota: 20 requests/min, 2,000/day, 7,200 audio-seconds/hour. To stay inside it there are
 * no partial transcripts and an utterance is only closed after at least 5 s of speech (max 15 s),
 * i.e. at most ~12 requests per minute.
 */
@ApplicationScoped
public class GroqWhisperSttProvider extends AbstractSegmentingSttProvider {

    @Inject
    CredentialsResolver credentials;

    @ConfigProperty(name = "zana.provider.groq.stt-model", defaultValue = "whisper-large-v3")
    String model;

    @ConfigProperty(name = "zana.provider.groq.min-utterance-ms", defaultValue = "5000")
    long minUtterance;

    @Override
    public String code() {
        return "GROQ_WHISPER";
    }

    @Override
    protected boolean partialsEnabled() {
        return false;
    }

    @Override
    protected long minUtteranceMs() {
        return minUtterance;
    }

    @Override
    public CompletionStage<Transcription> transcribe(byte[] wav, String language, boolean autoDetect) {
        var cfg = configs.find(code(), ProviderType.STT).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "https://api.groq.com/openai" : cfg.endpointUrl();
        return OpenAiCompatibleTranscription.call(base, credentials.requireApiKey(cfg.credentialsRef()), model,
                wav, language, autoDetect, cfg.timeoutMs());
    }
}
