# Multi-stage build for Notification-Processor (build context must be repo root)
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY pom.xml ./
COPY Common-SDK/pom.xml Common-SDK/
COPY Notification-API-Service/pom.xml Notification-API-Service/
COPY Notification-Processor/pom.xml Notification-Processor/
COPY Channel-Worker/pom.xml Channel-Worker/
COPY Audit-Service/pom.xml Audit-Service/

COPY Common-SDK/src Common-SDK/src
COPY Notification-Processor/src Notification-Processor/src

RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -pl Common-SDK,Notification-Processor -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /workspace/Notification-Processor/target/*.jar app.jar
RUN chown appuser:appgroup app.jar
USER appuser

EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -qO- http://localhost:8081/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
