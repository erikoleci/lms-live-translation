package com.tili.livetranslation.dto;

import com.tili.livetranslation.domain.ProviderConfig;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * {@code implemented}: an adapter for this provider code exists in the backend.
 * {@code credentialsConfigured}: the secret behind credentialsRef is set on the server
 * (the secret itself is never returned).
 */
public record ProviderConfigResponse(
        UUID id,
        String providerCode,
        String providerType,
        String displayName,
        int priority,
        boolean enabled,
        String credentialsRef,
        List<String> supportedLanguages,
        List<String> supportedVoices,
        Long costLimitCents,
        int timeoutMs,
        String fallbackProviderCode,
        String endpointUrl,
        boolean implemented,
        boolean credentialsConfigured,
        boolean paid
) {
    public static ProviderConfigResponse from(ProviderConfig c, boolean implemented, boolean credentialsConfigured,
                                              boolean paid) {
        return new ProviderConfigResponse(
                c.id, c.providerCode, c.providerType.name(),
                c.displayName != null ? c.displayName : c.providerCode,
                c.priority, c.enabled, c.credentialsRef,
                c.supportedLanguages == null || c.supportedLanguages.isBlank() ? List.of() : Arrays.asList(c.supportedLanguages.split(",")),
                c.supportedVoices == null || c.supportedVoices.isBlank() ? List.of() : Arrays.asList(c.supportedVoices.split(",")),
                c.costLimitCents, c.timeoutMs, c.fallbackProviderCode, c.endpointUrl,
                implemented, credentialsConfigured, paid
        );
    }
}
