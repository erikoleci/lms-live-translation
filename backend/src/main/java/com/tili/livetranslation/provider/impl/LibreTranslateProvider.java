package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TranslationProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/**
 * Open-source translation through a self-hosted LibreTranslate instance (Argos models,
 * spec 4.4 "LibreTranslate as wrapper"). Free; run with
 * {@code docker run -p 5000:5000 libretranslate/libretranslate --load-only it,en,sq}
 * and set provider_config.endpoint_url.
 */
@ApplicationScoped
public class LibreTranslateProvider implements TranslationProvider {

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @Override
    public String code() {
        return "LIBRETRANSLATE";
    }

    @Override
    public CompletionStage<String> translate(String text, String sourceLang, String targetLang,
                                             Map<String, String> glossaryContext) {
        var cfg = configs.find(code(), ProviderType.TRANSLATION).orElseThrow();
        String endpoint = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank()
                ? "http://localhost:5000" : cfg.endpointUrl();
        Map<String, Object> body = new HashMap<>();
        body.put("q", text);
        body.put("source", sourceLang == null ? "auto" : LanguageCodes.iso(sourceLang));
        body.put("target", LanguageCodes.iso(targetLang));
        body.put("format", "text");
        credentials.apiKey(cfg.credentialsRef()).ifPresent(k -> body.put("api_key", k));
        HttpRequest request = HttpRequest.newBuilder(Http.uri(endpoint, "/translate"))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Content-Type", "application/json")
                .POST(Http.jsonBody(body)).build();
        return Http.sendForJson(request).thenApply(root -> {
            String t = root.path("translatedText").asText("");
            if (t.isBlank()) throw new IllegalStateException("Empty LibreTranslate result");
            return t;
        });
    }
}
