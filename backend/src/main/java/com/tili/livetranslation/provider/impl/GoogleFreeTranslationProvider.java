package com.tili.livetranslation.provider.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.tili.livetranslation.provider.TranslationProvider;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import jakarta.enterprise.context.ApplicationScoped;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/**
 * Free, keyless translation through Google Translate's public web endpoint
 * (translate.googleapis.com, client=gtx). Supports Italian, English and Albanian.
 * Unofficial and rate-limited: good for the MVP and testing, swap for Azure/OpenAI/
 * a self-hosted LibreTranslate in production via provider_config priority.
 */
@ApplicationScoped
public class GoogleFreeTranslationProvider implements TranslationProvider {

    @Override
    public String code() {
        return "GOOGLE_FREE";
    }

    @Override
    public CompletionStage<String> translate(String text, String sourceLang, String targetLang,
                                             Map<String, String> glossaryContext) {
        String url = "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t"
                + "&sl=" + (sourceLang == null ? "auto" : LanguageCodes.iso(sourceLang))
                + "&tl=" + LanguageCodes.iso(targetLang)
                + "&q=" + Http.enc(text);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", Http.BROWSER_UA)
                .GET().build();
        return Http.sendForJson(request).thenApply(GoogleFreeTranslationProvider::parse);
    }

    static String parse(JsonNode root) {
        StringBuilder sb = new StringBuilder();
        JsonNode sentences = root.path(0);
        if (!sentences.isArray()) throw new IllegalStateException("Unexpected Google response");
        for (JsonNode sentence : sentences) {
            JsonNode part = sentence.path(0);
            if (part.isTextual()) sb.append(part.asText());
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) throw new IllegalStateException("Empty Google translation");
        return out;
    }
}
