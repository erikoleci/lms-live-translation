package com.tili.livetranslation.provider.impl;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.TextToSpeechProvider;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.Http;
import com.tili.livetranslation.provider.support.LanguageCodes;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/** Azure Neural TTS REST API (spec 4.5). Requires AZURE_SPEECH_KEY + AZURE_REGION. */
@ApplicationScoped
public class AzureTtsProvider implements TextToSpeechProvider {

    private static final Map<String, String[]> VOICES = Map.of(
            "IT", new String[]{"it-IT-ElsaNeural", "it-IT-DiegoNeural"},
            "EN", new String[]{"en-US-JennyNeural", "en-US-GuyNeural"},
            "SQ", new String[]{"sq-AL-AnilaNeural", "sq-AL-IlirNeural"});

    @Inject
    ProviderConfigCache configs;

    @Inject
    CredentialsResolver credentials;

    @Override
    public String code() {
        return "AZURE_TTS";
    }

    @Override
    public CompletionStage<byte[]> synthesize(String text, String language, String voice, String format) {
        var cfg = configs.find(code(), ProviderType.TTS).orElseThrow();
        String region = credentials.region(cfg.credentialsRef()).orElse("westeurope");
        String[] pair = VOICES.getOrDefault(language.toUpperCase(), VOICES.get("EN"));
        String azureVoice = "male".equals(LanguageCodes.gender(voice)) ? pair[1] : pair[0];
        String ssml = "<speak version='1.0' xml:lang='" + LanguageCodes.bcp47(language) + "'>"
                + "<voice name='" + azureVoice + "'>" + escape(text) + "</voice></speak>";
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("https://" + region + ".tts.speech.microsoft.com/cognitiveservices/v1"))
                .timeout(Duration.ofMillis(cfg.timeoutMs()))
                .header("Ocp-Apim-Subscription-Key", credentials.requireApiKey(cfg.credentialsRef()))
                .header("Content-Type", "application/ssml+xml")
                .header("X-Microsoft-OutputFormat", "audio-24khz-48kbitrate-mono-mp3")
                .header("User-Agent", "zana-live-translation")
                .POST(HttpRequest.BodyPublishers.ofString(ssml, StandardCharsets.UTF_8))
                .build();
        return Http.sendForBytes(request);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("'", "&apos;").replace("\"", "&quot;");
    }
}
