# syntax=docker/dockerfile:1

FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY pom.xml ./
RUN mvn --batch-mode --no-transfer-progress dependency:go-offline -DskipTests

COPY src ./src
RUN mvn --batch-mode --no-transfer-progress package -DskipTests \
    && cp target/service-flow-*.jar target/application.jar

FROM eclipse-temurin:21-jre-alpine AS runtime

ARG SERVICEFLOW_UID=10001
ARG SERVICEFLOW_GID=10001
RUN addgroup --system --gid "${SERVICEFLOW_GID}" serviceflow \
    && adduser --system --uid "${SERVICEFLOW_UID}" --ingroup serviceflow \
        --home /opt/serviceflow --disabled-password serviceflow

WORKDIR /opt/serviceflow
COPY --from=build --chown=serviceflow:serviceflow /workspace/target/application.jar ./application.jar

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError" \
    SPRING_PROFILES_ACTIVE=production

USER ${SERVICEFLOW_UID}:${SERVICEFLOW_GID}
EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=6 \
    CMD wget --no-verbose --tries=1 --spider http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-jar", "/opt/serviceflow/application.jar"]
