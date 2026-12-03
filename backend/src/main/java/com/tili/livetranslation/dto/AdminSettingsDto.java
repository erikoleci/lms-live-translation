package com.tili.livetranslation.dto;

import java.util.List;
import java.util.Map;

/**
 * Spec 12 "Admin Configuration". Provider priority/fallback lives in provider_config
 * (see /api/ai-providers); everything else an admin can configure is here.
 * All fields are optional on PATCH.
 */
public record AdminSettingsDto(
        List<String> enabledSourceLanguages,
        List<String> enabledTargetLanguages,
        Map<String, List<String>> voicesPerLanguage,
        Integer sessionMaxDurationMinutes,
        Integer maxParticipantsPerSession,
        Integer transcriptRetentionDays,
        Integer recordingRetentionDays,
        Boolean storeTranscripts,
        Boolean allowRecording,
        Boolean allowTranscriptExport,
        Long costBudgetPerSessionCents,
        String ttsFailureBehavior,
        Boolean lmsIntegrationEnabled,
        String lmsBaseUrl
) {}
