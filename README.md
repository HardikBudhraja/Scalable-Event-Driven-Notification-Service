# Scalable Event-Driven Notification Service

[![CI/CD - Build, Test, Docker & AWS ECS Deploy](https://github.com/HardikBudhraja/Scalable-Event-Driven-Notification-Service/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/HardikBudhraja/Scalable-Event-Driven-Notification-Service/actions/workflows/ci-cd.yml)

A production-oriented, event-driven notification platform built with **Java 21**, **Spring Boot 4.2.0**, **Apache Kafka (KRaft)**, **Redis**, **MongoDB**, **Docker**, and **AWS ECS Fargate**.

---

## Architecture Overview

```mermaid
flowchart LR
    Client["Client / Caller"] -->|"REST + x-tenant-id + Idempotency-Key"| API["Notification-API-Service (8080)"]
    API -->|"Rate Limit (Bucket4j) + Idempotency (SETNX) + Cache"| Redis[("Redis")]
    API -->|"Templates & Preferences"| Mongo[("MongoDB")]
    API -->|"IngestTopicDTO (key=userId)"| KIngest["Kafka: notification-ingest"]

    KIngest --> Proc["Notification-Processor (8081)"]
    Proc -->|"Cache-aside Prefs & Templates"| Redis
    Proc -->|"Fallback Reads"| Mongo
    Proc -->|"NotificationEvent"| KEmail["Kafka: notification-email"]
    Proc -->|"NotificationEvent"| KSms["Kafka: notification-sms"]
    Proc -->|"NotificationEvent"| KPush["Kafka: notification-push"]

    KEmail --> Worker["Channel-Worker (8083)"]
    KSms --> Worker
    KPush --> Worker
    Worker -->|"Dedup SETNX"| Redis
    Worker -->|"SMTP"| Mailpit["Mailpit / SMTP (1025/8025)"]

    API -->|"AuditEvent"| KAudit["Kafka: notification-audit"]
    Proc -->|"AuditEvent"| KAudit
    Worker -->|"AuditEvent"| KAudit
    Proc -.->|"Non-retryable / Exhausted Retries"| DLQ["*.dlq + Slack Alert"]
    Worker -.->|"Non-retryable / Exhausted Retries"| DLQ
    DLQ -->|"DEAD_LETTERED"| KAudit

    KAudit --> Audit["Audit-Service (8086)"]
    Audit -->|"notification_audits"| Mongo
    Client -->|"GET /api/v1/audits/{notificationId}"| Audit
```

### Notification Lifecycle Sequence

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant API as Notification-API-Service
    participant R as Redis
    participant K as Kafka
    participant P as Notification-Processor
    participant W as Channel-Worker
    participant A as Audit-Service

    C->>API: POST /api/v1/notification (x-tenant-id, Idempotency-Key)
    API->>R: Bucket4j token check + SETNX idem:api:{tenant}:{key}
    API->>K: Publish IngestTopicDTO -> notification-ingest
    API-->>C: 200 ApiResponse (X-Correlation-ID)

    K->>P: Consume notification-ingest
    P->>R: Check prefs:{tenantId}:{userId} & tpl:{id}
    alt Opted out or Quiet Hours
        P->>K: Emit AuditEvent (PREFERENCE_SKIPPED)
    else Allowed
        P->>P: Render {variables} in single pass
        P->>K: Publish NotificationEvent -> notification-email/sms/push
        P->>K: Emit AuditEvent (ROUTED)
    end

    K->>W: Consume channel topic
    W->>R: Atomic SETNX idem:worker:{notificationId}:{channel}
    W->>W: Dispatch via Email/Sms/Push Provider
    W->>K: Emit AuditEvent (SENT or FAILED -> Retry/DLQ)

    K->>A: Consume notification-audit
    A->>A: Idempotent save by eventId -> MongoDB
```

---

## Modules

| Module | Port | Responsibility |
|---|---|---|
| [Common-SDK](Common-SDK/README.md) | N/A | Shared `ApiResponse<T>`, `ResponseHandler`, `CorrelationIdFilter`, `CommonKafkaErrorAutoConfiguration`, `DeadLetterHandlerSupport`, DTOs/Records (`IngestTopicDTO`, `NotificationEvent`, `AuditEvent`, `UserPreferenceDTO`), exceptions, `CommonUtils` |
| `Notification-API-Service` | `8080` | Tenant auth filter, Bucket4j + Redis rate limiting (`429` + `Retry-After`), `Idempotency-Key` deduplication, Template CRUD/Search, User Preferences CRUD, Send Notification API |
| `Notification-Processor` | `8081` | Consumes `notification-ingest`, enforces opt-in & timezone quiet hours, renders templates, routes to channel topics, emits audit & DLT alerts |
| `Channel-Worker` | `8083` | Strategy-based `ChannelProvider`s (`EmailChannelProvider` via Mailpit/SMTP, `SmsChannelProvider`, `PushChannelProvider`), Redis consumer deduplication, exponential backoff retry & `.dlq` alerting |
| `Audit-Service` | `8086` | Idempotent `notification-audit` consumer (`eventId` `_id`), compound-indexed MongoDB timeline, paginated query REST APIs |

---

## Key Engineering Highlights
- **End-to-End Traceability:** `CorrelationIdFilter` (`HIGHEST_PRECEDENCE`) + `MDC` (`x-request-id`) across HTTP -> Kafka -> Workers -> Audit -> ECS JSON logs.
- **Two-Layer Idempotency:** Atomic Redis `SETNX` at API ingress (`Idempotency-Key`) and `Channel-Worker` (`idem:worker:{notificationId}:{channel}`) with failure rollback so retries are never blocked.
- **Fault Tolerance & DLQ:** `DefaultErrorHandler` with exponential backoff (`1s -> 2s -> 4s -> .dlq`), non-retryable exception classification (`ValidationException`, `JacksonException`), `DEAD_LETTERED` audit emission, and optional `SLACK_WEBHOOK_URL` alerts.
- **Distributed Rate Limiting:** Redis + Bucket4j CAS (`LettuceBasedProxyManager`) returning `429` + `Retry-After` with configurable fail-open resiliency.

---

## Quick Start (Docker Compose)

```powershell
# Low-RAM laptops (single Kafka node + capped JVM heaps):
docker compose -f docker-compose.lite.yml up --build

# Full 3-node KRaft Kafka cluster (+ optional UIs via --profile tools):
docker compose --profile tools up --build
```

| UI / Endpoint | URL |
|---|---|
| Notification API (Swagger UI) | `http://localhost:8080/swagger-ui.html` |
| Notification API (Health / Metrics) | `http://localhost:8080/actuator/health` |
| Audit Service (Swagger UI) | `http://localhost:8086/swagger-ui.html` |
| Audit Service (Health / Query API) | `http://localhost:8086/api/v1/audits` |
| Kafka UI | `http://localhost:8090` |
| Mailpit Web UI (Delivered Emails) | `http://localhost:8025` |
| Redis Insight | `http://localhost:5540` |

### Required Headers (`Notification-API-Service`)
- `x-tenant-id`: Valid UUID (required on `/api/**`)
- `X-Correlation-ID`: Optional trace ID (auto-generated if omitted)
- `Idempotency-Key`: Optional key for safe client retries on `POST /api/v1/notification`

---

## Build & Run Tests Locally

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\Notification-API-Service\mvnw.cmd clean test
```

## Load Testing (`k6`)

```powershell
k6 run load-test/k6-burst-test.js
# Exercise 429 rate-limiting on a single user:
k6 run -e SINGLE_USER=true load-test/k6-burst-test.js
```

## AWS ECS Fargate Deployment

See [infra/aws/README.md](infra/aws/README.md) for CloudFormation deployment (`deploy.ps1`) and zero-cost teardown (`teardown.ps1`).

---

## Live AWS Demo Screenshots

### 1. Create Notification Template (`POST /api/v1/template` - Swagger UI)
![Create Template in Swagger UI](docs/screenshots/swagger-create-template.png)

### 2. Send Notification with `Idempotency-Key` (`POST /api/v1/notification` - Swagger UI)
![Send Notification in Swagger UI](docs/screenshots/swagger-send-notification.png)

### 3. End-to-End Audit Trail (`GET /api/v1/audits/{notificationId}` - `ROUTED` -> `SENT`)
![AWS Audit Timeline JSON](docs/screenshots/aws-audit-timeline.png)
