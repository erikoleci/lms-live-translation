-- Free server-side STT via Groq (whisper-large-v3). Active as soon as GROQ_API_KEY is set on the server;
-- without the key the registry skips it and teachers keep using browser speech recognition.
INSERT INTO provider_config (provider_code, provider_type, priority, enabled, credentials_ref, supported_languages,
                             timeout_ms, fallback_provider_code, display_name, endpoint_url)
VALUES ('GROQ_WHISPER', 'STT', 5, true, 'groq', 'IT,EN,SQ', 20000, 'WHISPER_LOCAL',
        'Groq Whisper large-v3 (free tier)', 'https://api.groq.com/openai');
