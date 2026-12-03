# ZANA backend (Quarkus)

See the root [README](../README.md) for the full picture.

```bash
docker compose up -d      # PostgreSQL
mvn quarkus:dev           # http://localhost:8080  (Swagger UI: /q/swagger-ui, health: /q/health)
mvn verify                # tests (needs the PostgreSQL above)
```

Packages: `domain` (entities), `dto`, `rest`, `websocket`, `service` (session, transcript, translation,
TTS, recording, retention, usage), `provider` (STT/translation/TTS interfaces, `ProviderRegistry` with
priority, fallback, cost limits and circuit breaker; adapters in `provider/impl`), `security`
(dev header auth, join/WebSocket tokens, ownership checks).
