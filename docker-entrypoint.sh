#!/bin/sh
# Accepts a Render/Heroku style DATABASE_URL (postgres://user:pass@host:port/db) and maps it to the
# JDBC settings Quarkus expects. DB_URL / DB_USER / DB_PASSWORD still win when set explicitly.
if [ -n "$DATABASE_URL" ] && [ -z "$DB_URL" ]; then
  rest="${DATABASE_URL#*://}"
  creds="${rest%%@*}"
  hostdb="${rest#*@}"
  export DB_USER="${creds%%:*}"
  export DB_PASSWORD="${creds#*:}"
  export DB_URL="jdbc:postgresql://${hostdb}"
fi
exec java -Djava.awt.headless=true -XX:MaxRAMPercentage=70 ${JAVA_OPTS} -jar /app/quarkus-run.jar
