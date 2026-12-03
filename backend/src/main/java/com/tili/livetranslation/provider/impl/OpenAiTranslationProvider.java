package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TranslationProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.stream.Collectors;

/** OpenAI chat-completions translation (spec 4.4). Requires OPENAI_API_KEY. */
@ApplicationScoped
public class OpenAiTranslationProvider implements TranslationProvider {

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @ConfigProperty(name = "zana.provider.openai.translation-model", defaultValue = "gpt-4o-mini")
    String model;

    @Override
    public String code() {
        return "OPENAI_TRANSLATION";
    }

    @Override
    public CompletionStage<String> translate(String text, String sourceLang, String targetLang,
                                             Map<String, String> glossaryContext) {
        var cfg = configs.find(code(), ProviderType.TRANSLATION).orElseThrow();
        String base = cfg.endpointUrl() == null || cfg.endpointUrl().isBlank() ? "https://api.openai.com" : cfg.endpointUrl();
        String glossary = glossaryContext == null || glossaryContext.isEmpty() ? "" :
                "\nUse this terminology glossary: " + glossaryContext.entrySet().stream()
                        .map(e -> e.getKey() + " => " + e.getValue()).collect(Collectors.joining("; "));
        String system = "You translate live university lecture captions from "
                + LanguageCodes.englishName(sourceLang) + " to " + LanguageCodes.englishName(targetLang)
                + ". Preserve academic terminology, names and numbers. Output only the translation, no notes."
                + glossary;
        Map<String, Object> body = Map.of(
                "model", model,
                "temperature", 0,
                "messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", text)));
        HttpRequest request = HttpRequest.newBuilder(Http.uri(base, "/v1/chat/completions"))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Authorization", "Bearer " + credentials.requireApiKey(cfg.credentialsRef()))
                .header("Content-Type", "application/json")
                .POST(Http.jsonBody(body)).build();
        return Http.sendForJson(request).thenApply(root -> {
            String t = root.path("choices").path(0).path("message").path("content").asText("").trim();
            if (t.isBlank()) throw new IllegalStateException("Empty OpenAI translation");
            return t;
        });
    }
}
