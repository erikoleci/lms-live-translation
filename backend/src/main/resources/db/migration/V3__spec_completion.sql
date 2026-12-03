-- ==========================================================
-- V3: completes the data model against the functional spec
--   * admin_setting      -> spec 12 (admin configuration)
--   * live_session       -> last_activity_at (spec 4.1 "expire inactive sessions"),
--                           transcript_storage_enabled (spec 11 "store transcripts only if enabled")
--   * audio_recording    -> sample_rate_hz (needed to build a valid WAV file)
--   * tts_chunk          -> mime_type, size_bytes (served by GET .../tts-chunks/{id})
--   * usage_log          -> characters/seconds detail + success flag (spec 12 usage statistics)
--   * provider_config    -> display_name, endpoint_url (local workers / self-hosted LibreTranslate)
--   * free provider seeds (no paid account needed for the MVP)
-- ==========================================================

CREATE TABLE admin_setting (
    setting_key   VARCHAR(64) PRIMARY KEY,
    setting_value TEXT        NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO admin_setting (setting_key, setting_value) VALUES
    ('enabledSourceLanguages',       'IT,EN,SQ'),
    ('enabledTargetLanguages',       'IT,EN,SQ'),
    ('voicesPerLanguage',            '{"IT":["it-female-1","it-male-1"],"EN":["en-female-1","en-male-1"],"SQ":["sq-female-1"]}'),
    ('sessionMaxDurationMinutes',    '240'),
    ('maxParticipantsPerSession',    '300'),
    ('transcriptRetentionDays',      '90'),
    ('recordingRetentionDays',       '30'),
    ('storeTranscripts',             'true'),
    ('allowRecording',               'true'),
    ('allowTranscriptExport',        'true'),
    ('costBudgetPerSessionCents',    '500'),
    ('ttsFailureBehavior',           'DISABLE_AUDIO_KEEP_CAPTIONS'),
    ('lmsIntegrationEnabled',        'false'),
    ('lmsBaseUrl',                   '');

ALTER TABLE live_session ADD COLUMN last_activity_at TIMESTAMPTZ;
ALTER TABLE live_session ADD COLUMN transcript_storage_enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE live_session ADD COLUMN cost_spent_cents BIGINT NOT NULL DEFAULT 0;

ALTER TABLE audio_recording ADD COLUMN sample_rate_hz INTEGER;

ALTER TABLE tts_chunk ADD COLUMN mime_type VARCHAR(32);
ALTER TABLE tts_chunk ADD COLUMN size_bytes BIGINT;

ALTER TABLE usage_log ADD COLUMN success BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE usage_log ADD COLUMN latency_ms BIGINT;
CREATE INDEX idx_usage_log_created ON usage_log(created_at);

ALTER TABLE provider_config ADD COLUMN display_name VARCHAR(128);
ALTER TABLE provider_config ADD COLUMN endpoint_url VARCHAR(512);

-- ---------- free / keyless providers ----------
-- Translation chain: Google (free web endpoint) -> MyMemory -> LibreTranslate (self-hosted, disabled until configured)
UPDATE provider_config
   SET priority = 20, display_name = 'MyMemory (free)', fallback_provider_code = 'LIBRETRANSLATE'
 WHERE provider_code = 'MYMEMORY_FREE' AND provider_type = 'TRANSLATION';

INSERT INTO provider_config (provider_code, provider_type, priority, enabled, supported_languages, timeout_ms,
                             fallback_provider_code, display_name, cost_limit_cents)
VALUES ('GOOGLE_FREE', 'TRANSLATION', 10, true, 'IT,EN,SQ', 6000, 'MYMEMORY_FREE', 'Google Translate (free web endpoint)', 0);

INSERT INTO provider_config (provider_code, provider_type, priority, enabled, supported_languages, timeout_ms,
                             display_name, endpoint_url)
VALUES ('LIBRETRANSLATE', 'TRANSLATION', 30, false, 'IT,EN,SQ', 8000,
        'LibreTranslate (self-hosted)', 'http://localhost:5000');

INSERT INTO provider_config (provider_code, provider_type, priority, enabled, credentials_ref, supported_languages,
                             timeout_ms, fallback_provider_code, display_name)
VALUES ('OPENAI_TRANSLATION', 'TRANSLATION', 50, false, 'openai', 'IT,EN,SQ', 8000, 'GOOGLE_FREE', 'OpenAI (gpt-4o-mini)'),
       ('AZURE_TRANSLATOR', 'TRANSLATION', 60, false, 'azure-translator', 'IT,EN,SQ', 8000, 'GOOGLE_FREE', 'Azure Translator');

-- TTS chain: Google (free web endpoint) -> browser SpeechSynthesis on the student device (frontend fallback)
INSERT INTO provider_config (provider_code, provider_type, priority, enabled, supported_languages, supported_voices,
                             timeout_ms, display_name, cost_limit_cents)
VALUES ('GOOGLE_FREE_TTS', 'TTS', 10, true, 'IT,EN,SQ', 'it-female-1,en-female-1,sq-female-1', 8000,
        'Google TTS (free web endpoint)', 0);

INSERT INTO provider_config (provider_code, provider_type, priority, enabled, credentials_ref, supported_languages,
                             supported_voices, timeout_ms, fallback_provider_code, display_name, endpoint_url)
VALUES ('OPENAI_TTS', 'TTS', 50, false, 'openai', 'IT,EN,SQ',
        'it-female-1,it-male-1,en-female-1,en-male-1,sq-female-1', 10000, 'GOOGLE_FREE_TTS', 'OpenAI TTS', NULL),
       ('AZURE_TTS', 'TTS', 60, false, 'azure-speech', 'IT,EN,SQ',
        'it-female-1,it-male-1,en-female-1,en-male-1,sq-female-1', 10000, 'GOOGLE_FREE_TTS', 'Azure Neural TTS', NULL),
       ('PIPER_LOCAL', 'TTS', 70, false, NULL, 'IT,EN',
        'it-female-1,en-female-1', 10000, 'GOOGLE_FREE_TTS', 'Piper (local tts-worker)', 'http://localhost:5002');

-- STT: browser Web Speech API is the free default (no row needed). Server-side options, disabled until configured:
INSERT INTO provider_config (provider_code, provider_type, priority, enabled, supported_languages, timeout_ms,
                             fallback_provider_code, display_name, endpoint_url)
VALUES ('WHISPER_LOCAL', 'STT', 10, false, 'IT,EN,SQ', 30000, NULL,
        'faster-whisper (local stt-worker, OpenAI-compatible API)', 'http://localhost:8000');

INSERT INTO provider_config (provider_code, provider_type, priority, enabled, credentials_ref, supported_languages,
                             timeout_ms, fallback_provider_code, display_name)
VALUES ('OPENAI_WHISPER', 'STT', 20, false, 'openai', 'IT,EN,SQ', 30000, 'WHISPER_LOCAL', 'OpenAI Whisper (whisper-1)'),
       ('AZURE_SPEECH', 'STT', 30, false, 'azure-speech', 'IT,EN,SQ', 30000, 'WHISPER_LOCAL', 'Azure Speech to Text');
