# syntax=docker/dockerfile:1

FROM scratch AS layers

FROM eclipse-temurin:21-jdk-jammy AS deps

WORKDIR /workspace

COPY --chmod=0755 gradlew gradlew
COPY gradle gradle
COPY build.gradle settings.gradle gradle.properties ./

RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon dependencies

FROM deps AS builder

WORKDIR /workspace

COPY src/main src/main

RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon --build-cache bootJar

FROM builder AS extract

WORKDIR /workspace

RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination build/extracted

FROM eclipse-temurin:21-jre-jammy AS runtime

ARG UID=10001

RUN adduser \
        --disabled-password \
        --gecos "" \
        --home "/nonexistent" \
        --no-create-home \
        --shell "/usr/sbin/nologin" \
        --uid "${UID}" \
        appuser \
    && install -d -o appuser -g appuser /app/logs

WORKDIR /app
USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]

FROM runtime AS prod

COPY --chown=appuser:appuser --from=extract /workspace/build/extracted/dependencies/ ./
COPY --chown=appuser:appuser --from=extract /workspace/build/extracted/spring-boot-loader/ ./
COPY --chown=appuser:appuser --from=extract /workspace/build/extracted/snapshot-dependencies/ ./
COPY --chown=appuser:appuser --from=extract /workspace/build/extracted/application/ ./

FROM runtime AS prod-prebuilt

COPY --chown=appuser:appuser --from=layers dependencies/ ./
COPY --chown=appuser:appuser --from=layers spring-boot-loader/ ./
COPY --chown=appuser:appuser --from=layers snapshot-dependencies/ ./
COPY --chown=appuser:appuser --from=layers application/ ./

FROM gradle:9.4.1-jdk21-jammy AS dev

WORKDIR /workspace

USER root

RUN apt-get update \
    && apt-get install --yes --no-install-recommends inotify-tools \
    && rm -rf /var/lib/apt/lists/*

COPY --chmod=0755 gradlew gradlew
COPY gradle gradle
COPY build.gradle settings.gradle gradle.properties ./
COPY src src
COPY docker/dev-entrypoint.sh /usr/local/bin/dev-entrypoint.sh

RUN chmod +x /usr/local/bin/dev-entrypoint.sh \
    && chown -R gradle:gradle /workspace

EXPOSE 8080

CMD ["/usr/local/bin/dev-entrypoint.sh"]
