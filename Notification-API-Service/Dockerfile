# Multi-stage build for Notification-API-Service (build context must be repo root)
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

# Copy root reactor & module POMs first for better dependency layer caching
COPY pom.xml ./
COPY Common-SDK/pom.xml Common-SDK/
COPY Notification-API-Service/pom.xml Notification-API-Service/
COPY Notification-Processor/pom.xml Notification-Processor/
COPY Channel-Worker/pom.xml Channel-Worker/
COPY Audit-Service/pom.xml Audit-Service/

# Copy sources needed for Common-SDK + Notification-API-Service
COPY Common-SDK/src Common-SDK/src
COPY Notification-API-Service/src Notification-API-Service/src

RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -pl Common-SDK,Notification-API-Service -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Non-root runtime user for container security best practices
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /workspace/Notification-API-Service/target/*.jar app.jar
RUN chown appuser:appgroup app.jar
USER appuser

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
