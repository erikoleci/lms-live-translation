package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TextToSpeechProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/** OpenAI text-to-speech (spec 4.5). Requires OPENAI_API_KEY. */
@ApplicationScoped
public class OpenAiTtsProvider implements TextToSpeechProvider {

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @ConfigProperty(name = "zana.provider.openai.tts-model", defaultValue = "tts-1")
    String model;

    @Override
    public String code() {
        return "OPENAI_TTS";
    }

    @Override
    public CompletionStage<byte[]> synthesize(String text, String language, String voice, String format) {
        var cfg = configs.find(code(), ProviderType.TTS).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "https://api.openai.com" : cfg.endpointUrl();
        String openAiVoice = "male".equals(LanguageCodes.gender(voice)) ? "onyx" : "nova";
        HttpRequest request = HttpRequest.newBuilder(Http.uri(base, "/v1/audio/speech"))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Authorization", "Bearer " + credentials.requireApiKey(cfg.credentialsRef()))
                .header("Content-Type", "application/json")
                .POST(Http.jsonBody(Map.of("model", model, "voice", openAiVoice, "input", text,
                        "response_format", "mp3")))
                .build();
        return Http.sendForBytes(request);
    }
}
