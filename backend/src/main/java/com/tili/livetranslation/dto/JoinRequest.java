package com.tili.livetranslation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JoinRequest(
        @NotBlank String targetLanguage,
        @Size(max = 128) String anonymousName, // used when accessMode = OPEN and no SSO identity
        boolean audioEnabled,
        String voiceCode,
        boolean consentAccepted               // spec 11: consent notice before students join
) {}
