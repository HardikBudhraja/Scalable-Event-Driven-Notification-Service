# Common-SDK

Shared Maven library module (`com.notification.common:common-sdk`) used by all microservices in `scalable-notification-service`:

- `Notification-API-Service`
- `Notification-Processor`
- `Channel-Worker`
- `Audit-Service`

## Why This Exists
Without a shared library, DTOs (`IngestTopicDTO`), enums (`NotificationType`), constants, exceptions, and `CommonUtils` had to be copy-pasted across services. Any field rename in one service silently broke deserialization in another.

## Packaging Note (Maven vs Gradle)
- Packaged as `<packaging>jar</packaging>` **without** `spring-boot-maven-plugin`.
- Why? `spring-boot-maven-plugin` creates an executable fat JAR (`BOOT-INF/classes`) whose classes cannot be imported directly by other Maven modules. Leaving it out produces a standard importable JAR.
- The root [pom.xml](../pom.xml) acts as a Maven multi-module aggregator so running `mvnw` / `mvn install` at the root builds `Common-SDK` before the services that depend on it.

## Packages Included
- `com.notification.common.constants`: HTTP headers (`X-Correlation-ID`, `x-request-id`, `x-tenant-id`), MDC keys, Redis prefix, shared error strings
- `com.notification.common.context`: `NotificationContext` + `ThreadLocal`-backed `NotificationContextHolder`
- `com.notification.common.exception`: `AbstractException`, `ValidationException`, `ResourceNotFoundException`, `ExternalProviderTimeoutException`
- `com.notification.common.kafka`: `DeadLetterHandlerSupport` (`.dlq` logging, `DEAD_LETTERED` audit emission, optional Slack webhook alert)
- `com.notification.common.models`: `ApiResponse<T>`, `NotificationType`, `IngestTopicDTO`, `NotificationEvent`, `UserPreferenceDTO`, `AuditEvent`, `AuditStage`, `AbstractEntity`
- `com.notification.common.utils`: `CommonUtils` (`extractDynamicVariables`, `renderTemplate`, MDC/context readers, UUID/time helpers)
- `com.notification.common.web`: `ResponseHandler` (`ok`, `created`, `noContent`, `failure`) and `CorrelationIdFilter` (highest-precedence MDC + header filter)
- `com.notification.common.autoconfigure`: `CommonWebAutoConfiguration` (Servlet web apps) and `CommonKafkaErrorAutoConfiguration` (`DefaultErrorHandler` + exponential backoff + `.dlq` routing for Kafka consumers)

## Build & Test
```powershell
# From D:\scalable-notification-service
Notification-API-Service\mvnw.cmd -f Common-SDK\pom.xml clean install
```
