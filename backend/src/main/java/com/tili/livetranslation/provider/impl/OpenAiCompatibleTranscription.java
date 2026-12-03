package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.provider.BatchTranscriber.Transcription;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** POST /v1/audio/transcriptions — shared by OpenAI and OpenAI-compatible local whisper servers. */
final class OpenAiCompatibleTranscription {

    private OpenAiCompatibleTranscription() {}

    static CompletableFuture<Transcription> call(String baseUrl, String apiKey, String model, byte[] wav,
                                                 String language, boolean autoDetect, int timeoutMs) {
        Http.Multipart form = Http.multipart()
                .file("file", "utterance.wav", "audio/wav", wav)
                .field("model", model)
                .field("response_format", "verbose_json")
                .field("temperature", "0");
        if (!autoDetect && language != null) form.field("language", LanguageCodes.iso(language));
        HttpRequest.Builder b = HttpRequest.newBuilder(Http.uri(baseUrl, "/v1/audio/transcriptions"))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Content-Type", form.contentType());
        if (apiKey != null && !apiKey.isBlank()) b.header("Authorization", "Bearer " + apiKey);
        return Http.sendForJson(b.POST(form.publisher()).build()).thenApply(root -> new Transcription(
                root.path("text").asText(""),
                root.hasNonNull("language") ? root.get("language").asText() : language,
                null));
    }
}
