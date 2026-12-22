package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.dto.AdminSettingsDto;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.service.AdminSettingsService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.HashMap;
import java.util.Map;

/**
 * Public, non-sensitive runtime configuration for the frontend: enabled languages, voices,
 * whether server-side STT/TTS is active (otherwise the browser's own speech APIs are used).
 */
@Path("/api/config")
@Produces(MediaType.APPLICATION_JSON)
public class ConfigResource {

    @Inject
    AdminSettingsService settings;

    @Inject
    ProviderRegistry registry;

    @ConfigProperty(name = "zana.auth.dev-mode", defaultValue = "false")
    boolean devMode;

    @ConfigProperty(name = "quarkus.oidc.tenant-enabled", defaultValue = "false")
    boolean oidcEnabled;

    @GET
    public Map<String, Object> config() {
        AdminSettingsDto s = settings.get();
        Map<String, Object> out = new HashMap<>();
        out.put("supportedLanguages", com.tili.livetranslation.provider.support.Languages.ordered());
        out.put("enabledSourceLanguages", s.enabledSourceLanguages());
        out.put("enabledTargetLanguages", s.enabledTargetLanguages());
        out.put("voicesPerLanguage", s.voicesPerLanguage());
        out.put("maxParticipantsPerSession", s.maxParticipantsPerSession());
        out.put("sessionMaxDurationMinutes", s.sessionMaxDurationMinutes());
        out.put("allowRecording", s.allowRecording());
        out.put("allowTranscriptExport", s.allowTranscriptExport());
        out.put("storeTranscripts", s.storeTranscripts());
        out.put("serverStt", registry.hasUsable(ProviderType.STT));
        out.put("serverTts", registry.hasUsable(ProviderType.TTS));
        out.put("serverTranslation", registry.hasUsable(ProviderType.TRANSLATION));
        out.put("authMode", oidcEnabled ? "oidc" : (devMode ? "dev" : "password"));
        return out;
    }
}
