package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.provider.TextToSpeechProvider;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.TextChunker;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Free, keyless TTS through Google Translate's public speech endpoint (MP3, ~200 chars
 * per request; longer text is split and the MP3 frames concatenated). Supports Italian,
 * English and Albanian; it has a single voice per language, so every voice code maps to it.
 */
@ApplicationScoped
public class GoogleFreeTtsProvider implements TextToSpeechProvider {

    private static final int MAX_CHARS = 190;

    @Override
    public String code() {
        return "GOOGLE_FREE_TTS";
    }

    @Override
    public CompletionStage<byte[]> synthesize(String text, String language, String voice, String format) {
        List<String> parts = TextChunker.split(text, MAX_CHARS);
        CompletableFuture<ByteArrayOutputStream> acc = CompletableFuture.completedFuture(new ByteArrayOutputStream());
        for (int i = 0; i < parts.size(); i++) {
            final String part = parts.get(i);
            final int idx = i;
            final int total = parts.size();
            acc = acc.thenCompose(out -> fetch(part, language, idx, total).thenApply(bytes -> {
                out.writeBytes(bytes);
                return out;
            }));
        }
        return acc.thenApply(ByteArrayOutputStream::toByteArray);
    }

    private CompletableFuture<byte[]> fetch(String part, String language, int idx, int total) {
        String url = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob"
                + "&tl=" + LanguageCodes.iso(language)
                + "&total=" + total + "&idx=" + idx + "&textlen=" + part.length()
                + "&q=" + Http.enc(part);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", Http.BROWSER_UA)
                .header("Referer", "https://translate.google.com/")
                .GET().build();
        return Http.sendForBytes(request);
    }
}
