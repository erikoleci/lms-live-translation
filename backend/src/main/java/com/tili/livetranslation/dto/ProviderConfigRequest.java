package com.tili.livetranslation.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record ProviderConfigRequest(
        @NotBlank String providerCode,
        @NotBlank String providerType, // STT / TRANSLATION / TTS
        Integer priority,
        Boolean enabled,
        String credentialsRef,
        List<String> supportedLanguages,
        List<String> supportedVoices,
        Long costLimitCents,
        Integer timeoutMs,
        String fallbackProviderCode,
        String displayName,
        String endpointUrl
) {}
