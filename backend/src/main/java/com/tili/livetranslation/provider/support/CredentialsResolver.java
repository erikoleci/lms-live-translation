package com.tili.livetranslation.provider.support;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.ConfigProvider;

import java.util.Optional;

/**
 * Resolves provider_config.credentials_ref to secrets held only on the server
 * (spec 11: "Do not expose permanent AI API keys to frontend").
 *
 * credentials_ref "openai" -> zana.credentials.openai.api-key (env OPENAI_API_KEY), etc.
 */
@ApplicationScoped
public class CredentialsResolver {

    public Optional<String> apiKey(String ref) {
        return value(ref, "api-key");
    }

    public Optional<String> region(String ref) {
        return value(ref, "region");
    }

    public boolean isConfigured(String ref) {
        return ref == null || ref.isBlank() || apiKey(ref).isPresent();
    }

    public String requireApiKey(String ref) {
        return apiKey(ref).orElseThrow(() ->
                new IllegalStateException("Missing API key for credentials ref '" + ref + "'"));
    }

    private Optional<String> value(String ref, String field) {
        if (ref == null || ref.isBlank()) return Optional.empty();
        return ConfigProvider.getConfig()
                .getOptionalValue("zana.credentials." + ref + "." + field, String.class)
                .filter(v -> !v.isBlank());
    }
}
