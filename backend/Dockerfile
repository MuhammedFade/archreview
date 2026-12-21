# syntax=docker/dockerfile:1.7

# ---- build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# Optional: behind a TLS-inspecting corporate proxy, pass its CA with
#   docker build --secret id=ca,src=proxy-ca.crt --build-arg MAVEN_OPTS="-Dhttps.proxyHost=... -Dhttps.proxyPort=..."
ARG MAVEN_OPTS=""
ENV MAVEN_OPTS=${MAVEN_OPTS}
RUN --mount=type=secret,id=ca,required=false \
    if [ -f /run/secrets/ca ]; then \
      mkdir /tmp/ca && cd /tmp/ca \
      && awk '/BEGIN CERT/{n++} {print > ("cert" n ".pem")}' /run/secrets/ca \
      && for f in cert*.pem; do \
           keytool -importcert -noprompt -cacerts -storepass changeit -alias "extra-$f" -file "$f" >/dev/null 2>&1 || true; \
         done; \
    fi
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/archreview-api-*.jar extract --layers --launcher --destination /extracted

# ---- run ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
# Dependencies change less often than our code, so they get their own cached layers.
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness | grep -q UP || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
