-- Real-time streaming STT via Deepgram (nova-3). Highest priority; active as soon as DEEPGRAM_API_KEY
-- is set. Falls back to Groq Whisper, then browser STT.
INSERT INTO provider_config (provider_code, provider_type, priority, enabled, credentials_ref, supported_languages,
                             timeout_ms, fallback_provider_code, display_name, endpoint_url)
VALUES ('DEEPGRAM', 'STT', 1, true, 'deepgram', '', 20000, 'GROQ_WHISPER',
        'Deepgram nova-3 (real-time streaming)', 'https://api.deepgram.com');

-- Open every supported language for source and target (teacher and students pick any, change anytime).
-- empty supported_languages on a provider means "all languages".
UPDATE provider_config SET supported_languages = '' WHERE provider_type IN ('STT','TRANSLATION','TTS');

UPDATE admin_setting SET setting_value = 'SQ,EN,IT,DE,FR,ES,PT,NL,EL,RU,UK,PL,CS,SK,SL,HR,SR,BS,MK,BG,RO,HU,TR,SV,NO,DA,FI,ET,LV,LT,CA,AR,HE,FA,HI,UR,BN,TA,ID,MS,VI,TH,ZH,JA,KO,SW'
 WHERE setting_key IN ('enabledSourceLanguages','enabledTargetLanguages');
