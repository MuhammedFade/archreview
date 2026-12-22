# syntax=docker/dockerfile:1.7
# One container that serves the React app and the API from the same URL, sized for a
# 512 MB free instance. Build from the repo root:
#   docker build -f deploy/render/Dockerfile -t archreview-demo .
# Same origin means no CORS setup and no API URL to paste into the frontend.

# ---- frontend ----
FROM node:22-alpine AS web
WORKDIR /src
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
# Empty base URL: the app calls /api and /ws on the URL it was loaded from.
ENV VITE_API_BASE_URL="" VITE_DEMO_MODE="true"
RUN npm run build

# ---- backend, with the frontend bundled in ----
FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /src
COPY backend/pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=web /src/dist ./src/main/resources/static
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/archreview-api-*.jar extract --layers --launcher --destination /extracted

# ---- run ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=api /extracted/dependencies/ ./
COPY --from=api /extracted/spring-boot-loader/ ./
COPY --from=api /extracted/snapshot-dependencies/ ./
COPY --from=api /extracted/application/ ./
USER app
EXPOSE 8080
# Keep the JVM well inside 512 MB and start faster on a small CPU share.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k" \
    SPRING_PROFILES_ACTIVE="prod,render,demo"
HEALTHCHECK --interval=10s --timeout=3s --start-period=90s --retries=10 \
  CMD wget -qO- http://127.0.0.1:${PORT:-8080}/actuator/health/readiness | grep -q UP || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
