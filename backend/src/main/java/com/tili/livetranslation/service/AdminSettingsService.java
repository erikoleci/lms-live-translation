package com.tili.livetranslation.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.domain.AdminSetting;
import com.tili.livetranslation.dto.AdminSettingsDto;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reads/writes the admin_setting table. Values are cached in memory for a few
 * seconds because they are consulted on every transcript segment / provider call.
 */
@ApplicationScoped
public class AdminSettingsService {

    private static final long CACHE_TTL_MS = 5_000;
    private static final java.util.Set<String> ALL_LANGUAGES = com.tili.livetranslation.provider.support.Languages.codes();

    @Inject
    ObjectMapper mapper;

    private final AtomicReference<Snapshot> cache = new AtomicReference<>();

    private record Snapshot(AdminSettingsDto settings, long loadedAt) {}

    public AdminSettingsDto get() {
        Snapshot s = cache.get();
        if (s != null && System.currentTimeMillis() - s.loadedAt() < CACHE_TTL_MS) {
            return s.settings();
        }
        AdminSettingsDto loaded = QuarkusTransaction.joiningExisting().call(this::load);
        cache.set(new Snapshot(loaded, System.currentTimeMillis()));
        return loaded;
    }

    @Transactional
    public AdminSettingsDto update(AdminSettingsDto patch) {
        if (patch.enabledSourceLanguages() != null) put("enabledSourceLanguages", joinLangs(patch.enabledSourceLanguages()));
        if (patch.enabledTargetLanguages() != null) put("enabledTargetLanguages", joinLangs(patch.enabledTargetLanguages()));
        if (patch.voicesPerLanguage() != null) put("voicesPerLanguage", toJson(patch.voicesPerLanguage()));
        if (patch.sessionMaxDurationMinutes() != null) put("sessionMaxDurationMinutes", positive(patch.sessionMaxDurationMinutes(), "sessionMaxDurationMinutes"));
        if (patch.maxParticipantsPerSession() != null) put("maxParticipantsPerSession", positive(patch.maxParticipantsPerSession(), "maxParticipantsPerSession"));
        if (patch.transcriptRetentionDays() != null) put("transcriptRetentionDays", positive(patch.transcriptRetentionDays(), "transcriptRetentionDays"));
        if (patch.recordingRetentionDays() != null) put("recordingRetentionDays", positive(patch.recordingRetentionDays(), "recordingRetentionDays"));
        if (patch.storeTranscripts() != null) put("storeTranscripts", patch.storeTranscripts().toString());
        if (patch.allowRecording() != null) put("allowRecording", patch.allowRecording().toString());
        if (patch.allowTranscriptExport() != null) put("allowTranscriptExport", patch.allowTranscriptExport().toString());
        if (patch.costBudgetPerSessionCents() != null) put("costBudgetPerSessionCents", String.valueOf(Math.max(0, patch.costBudgetPerSessionCents())));
        if (patch.ttsFailureBehavior() != null) put("ttsFailureBehavior", patch.ttsFailureBehavior());
        if (patch.lmsIntegrationEnabled() != null) put("lmsIntegrationEnabled", patch.lmsIntegrationEnabled().toString());
        if (patch.lmsBaseUrl() != null) put("lmsBaseUrl", patch.lmsBaseUrl());
        cache.set(null);
        return load();
    }

    // ----- typed helpers used across services -----

    public Set<String> enabledSourceLanguages() { return new LinkedHashSet<>(get().enabledSourceLanguages()); }
    public Set<String> enabledTargetLanguages() { return new LinkedHashSet<>(get().enabledTargetLanguages()); }
    public int maxParticipantsPerSession() { return get().maxParticipantsPerSession(); }
    public int sessionMaxDurationMinutes() { return get().sessionMaxDurationMinutes(); }
    public boolean storeTranscripts() { return Boolean.TRUE.equals(get().storeTranscripts()); }
    public boolean allowRecording() { return Boolean.TRUE.equals(get().allowRecording()); }
    public boolean allowTranscriptExport() { return Boolean.TRUE.equals(get().allowTranscriptExport()); }
    public long costBudgetPerSessionCents() { return get().costBudgetPerSessionCents(); }
    public int transcriptRetentionDays() { return get().transcriptRetentionDays(); }
    public int recordingRetentionDays() { return get().recordingRetentionDays(); }

    public List<String> voicesFor(String language) {
        return get().voicesPerLanguage().getOrDefault(language, List.of());
    }

    // ----- internals -----

    private AdminSettingsDto load() {
        Map<String, String> raw = new HashMap<>();
        for (AdminSetting s : AdminSetting.<AdminSetting>listAll()) raw.put(s.key, s.value);
        return new AdminSettingsDto(
                splitLangs(raw.getOrDefault("enabledSourceLanguages", String.join(",", ALL_LANGUAGES))),
                splitLangs(raw.getOrDefault("enabledTargetLanguages", String.join(",", ALL_LANGUAGES))),
                parseVoices(raw.get("voicesPerLanguage")),
                intOr(raw.get("sessionMaxDurationMinutes"), 240),
                intOr(raw.get("maxParticipantsPerSession"), 300),
                intOr(raw.get("transcriptRetentionDays"), 90),
                intOr(raw.get("recordingRetentionDays"), 30),
                Boolean.parseBoolean(raw.getOrDefault("storeTranscripts", "true")),
                Boolean.parseBoolean(raw.getOrDefault("allowRecording", "true")),
                Boolean.parseBoolean(raw.getOrDefault("allowTranscriptExport", "true")),
                longOr(raw.get("costBudgetPerSessionCents"), 500L),
                raw.getOrDefault("ttsFailureBehavior", "DISABLE_AUDIO_KEEP_CAPTIONS"),
                Boolean.parseBoolean(raw.getOrDefault("lmsIntegrationEnabled", "false")),
                raw.getOrDefault("lmsBaseUrl", "")
        );
    }

    private void put(String key, String value) {
        AdminSetting s = AdminSetting.findById(key);
        if (s == null) {
            s = new AdminSetting();
            s.key = key;
            s.value = value;
            s.persist();
        } else {
            s.value = value;
            s.updatedAt = Instant.now();
        }
    }

    private Map<String, List<String>> parseVoices(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return mapper.readValue(json, new TypeReference<Map<String, List<String>>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid voicesPerLanguage", e);
        }
    }

    private static List<String> splitLangs(String csv) {
        return Arrays.stream(csv.split(",")).map(String::trim).map(String::toUpperCase)
                .filter(ALL_LANGUAGES::contains).distinct().toList();
    }

    private static String joinLangs(List<String> langs) {
        List<String> clean = langs.stream().map(String::toUpperCase).filter(ALL_LANGUAGES::contains).distinct().toList();
        if (clean.isEmpty()) throw new com.tili.livetranslation.exception.BadRequestException("At least one language must stay enabled");
        return String.join(",", clean);
    }

    private static String positive(int v, String field) {
        if (v <= 0) throw new com.tili.livetranslation.exception.BadRequestException(field + " must be > 0");
        return String.valueOf(v);
    }

    private static int intOr(String v, int def) {
        try { return v == null ? def : Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return def; }
    }

    private static long longOr(String v, long def) {
        try { return v == null ? def : Long.parseLong(v.trim()); } catch (NumberFormatException e) { return def; }
    }
}
