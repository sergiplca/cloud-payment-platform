# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build and test

Each service is an independent Gradle project under `services/<name>/`. All Gradle commands must be run from the service directory.

```bash
# Build
cd services/<service-name>
./gradlew build          # compiles, runs tests, produces JAR
./gradlew build -x test  # skip tests

# Test
./gradlew test
./gradlew test --tests "com.sergiplca.<package>.ClassName"
./gradlew test --tests "com.sergiplca.<package>.ClassName.methodName"
```

On Windows use `.\gradlew.bat` instead of `./gradlew`.

## Running locally

All infrastructure is defined in `infra/docker/`. Before starting, create two env files there:

- `.postgres_env` — `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB=cloud-payment-platform`
- `.services_env` — `SPRING_PROFILES_ACTIVE=docker`, `POSTGRES_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `REDIS_HOST=redis`, `REDIS_PORT=6379`, `TOKEN_SECRET`

```bash
cd infra/docker
docker compose up -d
docker compose down       # stop
docker compose down -v    # stop and wipe volumes
```

Swagger UI aggregates all services at `http://localhost:8080/swagger-ui.html`.

## Architecture

Five Spring Boot 4 / Java 17 services communicating via REST and Kafka:

```
Client → API Gateway (8080) → order-service (8081)
                             → payment-service (8082)
                             → payment-assistant-service (8084)
         notification-service (8083) [Kafka consumer only, no external exposure]
```

**API Gateway** — single entry point; handles user creation, HMAC-style JWT issuance, and request routing. Internal services are not directly accessible.

**Order Service** — manages order lifecycle. Payment Service validates order existence via synchronous OpenFeign call to this service before accepting a payment.

**Payment Service** — creates payments, enforces idempotency, and publishes events. Two mechanisms worth knowing:
- *Idempotency*: `PaymentIdempotencyFilter` (OncePerRequestFilter) checks the `Idempotency-Key` header, hashes the request body with SHA-256, and uses Redis to detect duplicate or in-flight requests.
- *Outbox*: payment + `OutboxEvent` are written in the same DB transaction; `OutboxScheduler` polls every 2 s and publishes unsent events to Kafka.

**Notification Service** — consumes `payments.payment.created` Kafka events, persists a `PaymentNotification` record. Deduplicates by `event_id` unique constraint.

**Payment Assistant Service** — RAG pipeline:
1. Kafka consumer indexes incoming payment events as vector embeddings in PostgreSQL (`pgvector`).
2. `POST /v1/assistant/query` embeds the question via Ollama (`nomic-embed-text`), does cosine similarity search (`<=>` operator) scoped to the authenticated user's `userId`, and passes top-5 hits as context to Ollama (`llama3.2:3b`) via Spring AI `ChatClient`.

## Database

Single PostgreSQL 14 instance with `pgvector` extension; each service owns a separate schema:

| Service | Schema |
|---|---|
| api-gateway | `apigateway` |
| order-service | `orderservice` |
| payment-service | `paymentservice` |
| notification-service | `notificationservice` |
| payment-assistant-service | `paymentassistantservice` |

Schema changes go through Flyway migrations at `src/main/resources/db/migration/`. Hibernate is set to `ddl-auto: validate` (never auto-creates tables).

## Auth model

API Gateway's `TokenService` issues an HMAC-signed (HS256) JWT on `/auth/token` using the shared `TOKEN_SECRET`. Downstream services do not trust the gateway blindly — each one (`order-service`, `payment-service`, `payment-assistant-service`) independently validates the JWT via Spring Security's OAuth2 Resource Server (`NimbusJwtDecoder` built from the same secret). Service methods pull the caller's identity out of the security context with `((Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal()).getClaim("userId")` and use it to stamp new rows (`Order.userId`, `Payment.userId`) and scope lookups (`OrderRepository.findByIdAndUserId`, the assistant's vector search). When adding a new endpoint or entity that belongs to a user, follow this same stamp-on-write / filter-on-read convention.

## Key patterns and conventions

- **MapStruct** mappers (generated at compile time) handle all DTO↔entity conversions. The `MapStructConfig` in each service sets `componentModel = "spring"`.
- **Lombok** — `@RequiredArgsConstructor`, `@Builder`, `@Slf4j` used throughout; no field injection.
- **OpenFeign** clients for inter-service REST calls (payment-service → order-service, payment-assistant → Ollama raw API).
- **Spring AI** `ChatClient` (Ollama) wraps LLM interaction in payment-assistant-service. Configuration is in `ChatConfig`.
- **Correlation ID** — `CorrelationIdFilter` propagates an `X-Correlation-ID` header through requests and puts it in MDC for structured log output.
- **Swagger** — each service defines its own `@Tag` annotations via a `*SwaggerSpec` interface; the gateway aggregates them.
- **Integration tests** use Testcontainers (real PostgreSQL + Kafka). Tests are annotated with `@IntegrationTest` (a composed annotation with `@SpringBootTest` + `@ActiveProfiles("test")` + `@Testcontainers`). WireMock is used to stub external HTTP dependencies in payment-service integration tests.

## Testing conventions
- Test class name should be the same as the main class with 'Test' at the end. For example, main class `PaymentService` should have its test class named `PaymentServiceTest`.
- Test classes should be placed under test package, and in the same package name as the main class being tested.
- Test methods should be named using given-when-then and camelcase. FOr example `givenMissingIdempotencyKeyFilterWhenFilterThenBadRequest`
- Frameworks to be used are JUnit5, Mockito for mocks and verifies and AssertJ for basic assertions.
- Integration tests should be annotated with @IntegrationTest. This is a custom annotation found in order-service. Create it if not present in the service being worked on.
- Fixtures are static factory methods and should be placed inside fixtures/ package. Reuse them all over the place.
- Never do `assertThat(true)` just for coverage purposes. A test should test one single behavior and its edge cases.

## Branch naming conventions
- For new features, use `feature/claude/<feature_description>` so humans can keep track of branches opened by Claude.
- For bug fixes, same deal: `bugfix/claude/<bug_description>`.

## Kafka topic

The single event topic is `payments.payment.created`. Payment Service produces; Notification Service and Payment Assistant Service each consume independently with their own consumer groups.

## Observability stack (infra)

Prometheus + Grafana (metrics), Zipkin (distributed traces). Actuator endpoints are enabled on each service. Not yet wired in docker-compose as of current state — see `docs/roadmap.md`.

## ADRs

Significant decisions are recorded in `docs/adr/`. Read them before changing cross-cutting concerns (Outbox, idempotency, RAG, resilience, observability).
