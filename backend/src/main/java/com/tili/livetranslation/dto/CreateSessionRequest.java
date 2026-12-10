package com.tili.livetranslation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Spec 3/4.1: session settings chosen by the teacher. */
public record CreateSessionRequest(
        @NotBlank @Size(max = 255) String title,
        String courseId,
        String sourceLanguage,                    // language code, or AUTO / blank for auto-detect
        boolean autoDetectSource,
        List<String> targetLanguages,             // optional: empty = students pick any language
        String accessMode,                        // OPEN / CLOSED, defaults to OPEN
        Boolean recordingEnabled,
        Boolean studentTranscriptDownloadEnabled,
        Boolean transcriptStorageEnabled,
        Integer maxParticipants
) {}
