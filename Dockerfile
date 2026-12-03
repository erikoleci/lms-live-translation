# Single deployable image: the Vue SPA is built and served by Quarkus as static resources,
# so REST, WebSockets and the UI share one origin.

# --- 1. frontend ---
FROM node:22-alpine AS frontend
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY index.html vite.config.js ./
COPY public public
COPY src src
RUN npm run build

# --- 2. backend ---
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /workspace
COPY backend/pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/dist src/main/resources/META-INF/resources
RUN mvn -B -ntp clean package -DskipTests

# --- 3. runtime ---
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /workspace/target/quarkus-app/lib/ /app/lib/
COPY --from=backend /workspace/target/quarkus-app/*.jar /app/
COPY --from=backend /workspace/target/quarkus-app/app/ /app/app/
COPY --from=backend /workspace/target/quarkus-app/quarkus/ /app/quarkus/
COPY docker-entrypoint.sh /app/docker-entrypoint.sh
RUN mkdir -p /app/data && chmod +x /app/docker-entrypoint.sh
ENV ZANA_STORAGE_DIR=/app/data
EXPOSE 8080
ENTRYPOINT ["/app/docker-entrypoint.sh"]
