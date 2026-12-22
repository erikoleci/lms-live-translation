# ZANA — LMS Live Translation & Captioning

A Wordly-like live translation module for TILI. A teacher starts a live session, students join with a
QR code and get real-time **captions**, **translations** (Italian, English, Albanian) and **translated
audio** on their own devices.

```
/            Vue 3 + Vite + Vuetify frontend
/backend     Java 21 + Quarkus backend (REST + WebSockets, PostgreSQL)
Dockerfile   one image: Quarkus serves the built frontend (UI, API and WebSockets on one origin)
```

## Run it

**Everything with Docker** (PostgreSQL + app):

```bash
docker compose up --build          # http://localhost:8080
```

**Development** (hot reload):

```bash
cd backend && docker compose up -d && mvn quarkus:dev    # API on :8080, Swagger UI at /q/swagger-ui
npm install && npm run dev                                 # UI on :5000 (proxies /api and /ws to :8080)
```

Open `/#/teacher`, create a session, press **Fillo**, and open the join link/QR on another device.

## Free by default — no paid AI account needed

| Step | Default (free) | Optional upgrades (enable in *Admin → Providers*) |
|---|---|---|
| Speech-to-text | `GROQ_WHISPER` (free Groq tier, any browser) when `GROQ_API_KEY` is set; otherwise the teacher's browser (Web Speech API, Chrome/Edge) | `WHISPER_LOCAL` (faster-whisper worker, free & private), `OPENAI_WHISPER`, `AZURE_SPEECH` |
| Translation | `GOOGLE_FREE` → falls back to `MYMEMORY_FREE` | `LIBRETRANSLATE` (self-hosted, free), `OPENAI_TRANSLATION`, `AZURE_TRANSLATOR` |
| Text-to-speech | `GOOGLE_FREE_TTS` (MP3, also Albanian) → student device voice if no server TTS | `PIPER_LOCAL`, `OPENAI_TTS`, `AZURE_TTS` |

Notes:
* The free Google translate endpoint is often blocked from cloud/datacenter IPs; the fallback chain and a
  circuit breaker then move to MyMemory automatically. Set `MYMEMORY_EMAIL` to raise MyMemory's free quota
  from ~5k to ~50k words/day, or run LibreTranslate (`docker compose --profile local-ai up`).
* Paid providers only run when their key is set on the server **and** the admin enables them. Keys are
  read from environment variables (`OPENAI_API_KEY`, `AZURE_SPEECH_KEY`, `AZURE_REGION`,
  `AZURE_TRANSLATOR_KEY`, …) and are never sent to the browser.
* Provider priority, fallback, timeouts, languages, voices and monthly cost limits are edited at runtime
  (no code change); every call is logged in `usage_log` (no audio or text stored there).

## How it maps to the specification

| Spec | Where |
|---|---|
| 4.1 Session management, states `CREATED/WAITING/ACTIVE/PAUSED/ENDED/FAILED/EXPIRED`, OPEN/CLOSED access, auto-expiry, max duration | `SessionService`, `SessionExpiryScheduler`, `PATCH /api/sessions/{id}/state` |
| 4.2 Audio capture: permission, level meter, mute, reconnect, no-audio warning, 16 kHz PCM16 chunks of 250 ms, optional server-side recording | `useAudio.js`, `TeacherAudioSocket`, `RecordingService` |
| 4.3 STT partial/final, confidence, timestamps, language detection | `AbstractSegmentingSttProvider` (VAD + utterances), `useBrowserStt.js` |
| 4.4 Translation: debounced partials, final re-translation, cache, fallback | `TranslationOrchestrator`, `ProviderRegistry` |
| 4.5 TTS only for requested languages/voices, per-student queue without overlap, AI voice disclosure, fallback "disable audio, keep captions" | `TtsOrchestrator`, `useTtsQueue.js`, `LiveCaptions.vue` |
| 4.6 On-premise engine | `WHISPER_LOCAL`, `LIBRETRANSLATE`, `PIPER_LOCAL` adapters + `docker-compose.yml` profile `local-ai` |
| 6.1 REST endpoints | `backend/.../rest/*` (OpenAPI at `/q/openapi`) |
| 6.2 WebSockets + events | `/ws/sessions/{id}/teacher-audio`, `/ws/sessions/{id}/student`, `/ws/admin/live-sessions/{id}` (+ `/teacher-text` for browser STT) |
| 6.3 Provider abstraction + fallback | `SpeechToTextProvider`, `TranslationProvider`, `TextToSpeechProvider`, `ProviderRegistry` |
| 8 Data model | Flyway migrations `V1`–`V3` |
| 9 Realtime rules (sequence numbers, final replaces partial, latency) | `TranscriptService` |
| 11 Security & privacy | no raw audio by default, transcript storage switch, retention purge (`RetentionScheduler`), signed short-lived join tokens (`WsTokenService`), consent notice, export can be disabled |
| 12 Admin configuration | `/api/admin/settings`, *Admin → Cilësimet* |
| Usage statistics | `/api/admin/usage`, *Admin → Statistika* |

## Accounts and roles

| Role | Created by | Sees |
|---|---|---|
| Superadmin | `ZANA_SUPERADMIN_EMAIL` / `ZANA_SUPERADMIN_PASSWORD` at startup | everything: admins, all teachers and sessions, costs, AI providers, settings |
| Admin | superadmin | own teachers, their sessions, live monitor and statistics (no costs, no settings) |
| Teacher | admin | own sessions and transcripts |
| Student | nobody, joins with a code | the session it joined |

* New accounts get a one-time password, shown once to whoever created them. It must be changed at first login;
  until then the account can do nothing else. Nothing is e-mailed automatically.
* Disabling an account or resetting its password takes effect on the next request. Disabling an admin also
  locks out its teachers. Accounts with sessions or teachers can be disabled, not deleted.
* `ZANA_DEMO_ACCOUNTS` creates trial accounts at startup (format in `DemoAccounts.java`, hashed passwords only).
  Empty it and change or disable those accounts before real use.
* Lost superadmin password: set a new `ZANA_SUPERADMIN_PASSWORD` and `ZANA_SUPERADMIN_RESET=true`, restart,
  sign in, then remove the reset variable.
* Endpoints: `/api/auth/login`, `/api/auth/me`, `/api/auth/change-password`, `/api/users`.
* Optional Keycloak SSO on the API: `OIDC_ENABLED=true`, `OIDC_URL`, `OIDC_CLIENT_ID`, `OIDC_CLIENT_SECRET`
  (roles `superadmin` / `admin` / `teacher` from `realm_access.roles`). The web login uses e-mail and password.
* `ZANA_AUTH_DEV_MODE=true` trusts `X-Zana-User` / `X-Zana-Roles` headers. Tests only, never on a public server.
* Set `ZANA_TOKEN_SECRET` to a long random value; without it everybody is signed out at every restart.

## Configuration (environment)

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local `zana_live` | PostgreSQL |
| `ZANA_PUBLIC_BASE_URL` | `http://localhost:5000` | public frontend URL used in QR codes |
| `ZANA_STORAGE_DIR` | `./data` | TTS audio chunks and optional recordings |
| `ZANA_SUPERADMIN_EMAIL`, `ZANA_SUPERADMIN_PASSWORD` | – | first superadmin, password min. 10 characters |
| `ZANA_LOGIN_TTL_HOURS` | `168` | how long a login lasts |
| `ZANA_TOKEN_SECRET` | random per start | signs login, join and WebSocket tokens |
| `VITE_CONTACT_EMAIL` | – | contact link in the landing page footer (build time) |
| `ZANA_REDIS_ENABLED`, `REDIS_URL` | `false` | Redis pub/sub for horizontal scaling |
| `ALLOWED_ORIGINS` | `*` | CORS when the UI is hosted elsewhere |
| `VITE_API_BASE_URL` / `VITE_WS_BASE_URL` | same origin | only when the frontend is deployed separately (e.g. Vercel) |

## Tests

`cd backend && mvn verify` runs an end-to-end API/WebSocket flow against PostgreSQL
(create → join → speak → partial/final → pause → end → export). CI (`.github/workflows/ci.yml`) also builds
the frontend and the Docker image, and checks the free providers against the live services.

## Not in this MVP (spec "Phase 2")

Glossary support, speaker diarization, lecture summaries, gradebook integration, multi-teacher sessions,
recorded-lecture upload, AWS providers, LMS course-membership checks (hook in `LmsIntegrationService`) and
attaching transcripts to the LMS course.
