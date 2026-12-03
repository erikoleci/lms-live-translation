package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TextToSpeechProvider;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/**
 * Local neural TTS through a Piper HTTP worker (spec 4.6 "tts-worker"), e.g.
 * {@code python -m piper.http_server -m it_IT-paola-medium}. Returns WAV.
 */
@ApplicationScoped
public class PiperTtsProvider implements TextToSpeechProvider {

    @Inject
    ProviderConfigCache configs;

    @Override
    public String code() {
        return "PIPER_LOCAL";
    }

    @Override
    public CompletionStage<byte[]> synthesize(String text, String language, String voice, String format) {
        var cfg = configs.find(code(), ProviderType.TTS).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "http://localhost:5002" : cfg.endpointUrl();
        HttpRequest request = HttpRequest.newBuilder(Http.uri(base, "/"))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Content-Type", "application/json")
                .POST(Http.jsonBody(Map.of("text", text)))
                .build();
        return Http.sendForBytes(request);
    }

    @Override
    public String mimeType() {
        return "audio/wav";
    }
}
