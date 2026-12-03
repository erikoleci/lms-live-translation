package com.tili.livetranslation.provider.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.tili.livetranslation.provider.TranslationProvider;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

/**
 * Free, keyless translation via the MyMemory API (api.mymemory.translated.net).
 * ~5,000 words/day anonymously, ~50,000/day when {@code MYMEMORY_EMAIL} is set.
 */
@ApplicationScoped
public class MyMemoryTranslationProvider implements TranslationProvider {

    @ConfigProperty(name = "zana.provider.mymemory.email")
    Optional<String> email;

    @Override
    public String code() {
        return "MYMEMORY_FREE";
    }

    @Override
    public CompletionStage<String> translate(String text, String sourceLang, String targetLang,
                                             Map<String, String> glossaryContext) {
        String url = "https://api.mymemory.translated.net/get?q=" + Http.enc(text)
                + "&langpair=" + Http.enc(LanguageCodes.iso(sourceLang) + "|" + LanguageCodes.iso(targetLang))
                + email.filter(e -> !e.isBlank()).map(e -> "&de=" + Http.enc(e)).orElse("");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .GET().build();
        return Http.sendForJson(request).thenApply(root -> {
            int status = root.path("responseStatus").asInt(200);
            JsonNode data = root.path("responseData");
            String translated = data.path("translatedText").asText("");
            if (status != 200 || translated.isBlank() || translated.startsWith("MYMEMORY WARNING")) {
                throw new IllegalStateException("MyMemory error: " + root.path("responseDetails").asText(translated));
            }
            return translated;
        });
    }
}
