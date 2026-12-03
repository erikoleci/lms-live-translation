package com.tili.livetranslation.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Public, unauthenticated payload returned before a student joins. */
public record JoinInfoResponse(
        UUID sessionId,
        String title,
        String courseId,
        String joinCode,
        String sourceLanguage,
        List<String> targetLanguages,
        String status,
        String accessMode,
        boolean requiresAuthentication,
        long currentParticipants,
        int maxParticipants,
        boolean recordingEnabled,
        boolean studentTranscriptDownloadEnabled,
        Map<String, List<String>> voices
) {}
