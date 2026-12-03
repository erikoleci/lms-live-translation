package com.tili.livetranslation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Spec 3/4.1: session settings chosen by the teacher. */
public record CreateSessionRequest(
        @NotBlank @Size(max = 255) String title,
        String courseId,
        @NotBlank String sourceLanguage,          // IT / EN / SQ
        boolean autoDetectSource,
        @NotEmpty List<String> targetLanguages,   // IT / EN / SQ
        String accessMode,                        // OPEN / CLOSED, defaults to OPEN
        Boolean recordingEnabled,
        Boolean studentTranscriptDownloadEnabled,
        Boolean transcriptStorageEnabled,
        Integer maxParticipants
) {}
