package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TranslationProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/** Azure AI Translator v3 (spec 4.4). Requires AZURE_TRANSLATOR_KEY (+ AZURE_TRANSLATOR_REGION). */
@ApplicationScoped
public class AzureTranslatorProvider implements TranslationProvider {

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @Override
    public String code() {
        return "AZURE_TRANSLATOR";
    }

    @Override
    public CompletionStage<String> translate(String text, String sourceLang, String targetLang,
                                             Map<String, String> glossaryContext) {
        var cfg = configs.find(code(), ProviderType.TRANSLATION).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank()
                ? "https://api.cognitive.microsofttranslator.com" : cfg.endpointUrl();
        String url = base + "/translate?api-version=3.0&to=" + LanguageCodes.iso(targetLang)
                + (sourceLang == null ? "" : "&from=" + LanguageCodes.iso(sourceLang));
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Ocp-Apim-Subscription-Key", credentials.requireApiKey(cfg.credentialsRef()))
                .header("Content-Type", "application/json");
        credentials.region(cfg.credentialsRef()).ifPresent(r -> b.header("Ocp-Apim-Subscription-Region", r));
        HttpRequest request = b.POST(Http.jsonBody(List.of(Map.of("Text", text)))).build();
        return Http.sendForJson(request).thenApply(root -> {
            String t = root.path(0).path("translations").path(0).path("text").asText("");
            if (t.isBlank()) throw new IllegalStateException("Empty Azure translation");
            return t;
        });
    }
}
