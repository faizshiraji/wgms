# Production image: Spring Boot API + embedded WhatsApp bridge (Node + Chromium)
# Build from repo root: docker build -f docker/Dockerfile -t wgms:latest .

FROM maven:3.9-eclipse-temurin-17 AS java-build
WORKDIR /build/backend
COPY backend/pom.xml .
RUN mvn dependency:go-offline -q
COPY backend/src ./src
RUN mvn package -DskipTests -q

FROM node:20-bookworm-slim AS bridge-deps
WORKDIR /bridge
COPY whatsapp-bridge/package.json whatsapp-bridge/package-lock.json ./
RUN npm ci --omit=dev
COPY whatsapp-bridge/src ./src

FROM eclipse-temurin:17-jre-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends \
    chromium \
    nodejs \
    curl \
    ca-certificates \
    fonts-liberation \
    libnss3 \
    libatk-bridge2.0-0 \
    libgtk-3-0 \
    libx11-xcb1 \
    libxcomposite1 \
    libxdamage1 \
    libxrandr2 \
    libgbm1 \
    libasound2 \
    && rm -rf /var/lib/apt/lists/*

ENV CHROME_PATH=/usr/bin/chromium
ENV PUPPETEER_SKIP_CHROMIUM_DOWNLOAD=true
ENV PUPPETEER_EXECUTABLE_PATH=/usr/bin/chromium
ENV NODE_EXECUTABLE=node
ENV BRIDGE_WORKING_DIR=/app/whatsapp-bridge
ENV WGMS_MEDIA_DIR=/data/media
ENV WWEBJS_DATA_PATH=/data/wwebjs_auth
ENV WGMS_BRIDGE_LOG_FILE=/data/bridge.log

WORKDIR /app
COPY --from=java-build /build/backend/target/*.jar app.jar
COPY --from=bridge-deps /bridge /app/whatsapp-bridge

RUN mkdir -p /data/media /data/wwebjs_auth

VOLUME ["/data"]
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=5 \
  CMD curl -fsS http://localhost:8080/api/auth/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
