package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.concurrent.CompletionStage;

/**
 * Azure Speech to Text, REST "short audio" API (spec 4.3). Requires AZURE_SPEECH_KEY + AZURE_REGION.
 * Utterances are capped at 15 s by the segmenter, well under the API's 60 s limit.
 */
@ApplicationScoped
public class AzureSpeechSttProvider extends AbstractSegmentingSttProvider {

    @Inject
    CredentialsResolver credentials;

    @Override
    public String code() {
        return "AZURE_SPEECH";
    }

    @Override
    protected boolean partialsEnabled() {
        return false;
    }

    @Override
    public CompletionStage<Transcription> transcribe(byte[] wav, String language, boolean autoDetect) {
        var cfg = configs.find(code(), ProviderType.STT).orElseThrow();
        String region = credentials.region(cfg.credentialsRef()).orElse("westeurope");
        String lang = LanguageCodes.bcp47(language == null ? "EN" : language);
        String url = "https://" + region + ".stt.speech.microsoft.com/speech/recognition/conversation/"
                + "cognitiveservices/v1?format=detailed&language=" + lang;
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Ocp-Apim-Subscription-Key", credentials.requireApiKey(cfg.credentialsRef()))
                .header("Content-Type", "audio/wav; codecs=audio/pcm; samplerate=16000")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(wav))
                .build();
        return Http.sendForJson(request).thenApply(root -> {
            String status = root.path("RecognitionStatus").asText("");
            if ("NoMatch".equals(status) || "InitialSilenceTimeout".equals(status)) {
                return new Transcription("", language, null);
            }
            if (!"Success".equals(status)) throw new IllegalStateException("Azure STT status " + status);
            var best = root.path("NBest").path(0);
            Float conf = best.hasNonNull("Confidence") ? (float) best.get("Confidence").asDouble() : null;
            return new Transcription(root.path("DisplayText").asText(""), language, conf);
        });
    }
}
