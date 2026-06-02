# Event Ledger

Two Spring Boot microservices for processing financial transaction events with idempotency, chronological event reads, trace propagation, structured logs, health checks, metrics, and Gateway resiliency.

## 1. Requirement Analysis

The assignment asks for an Event Ledger made of two independently runnable services:

- **Event Gateway API** receives public event requests, validates them, enforces idempotency by `eventId`, stores accepted event records locally, and calls the internal Account Service.
- **Account Service** owns account balances and transaction history in its own database. It applies credits and debits and protects itself against duplicate `eventId`s.
- Events can arrive out of order, so event listing is sorted by `eventTimestamp`; balance calculation is additive and therefore independent of arrival order.
- If Account Service is unavailable, Gateway write paths return `503` and Gateway read paths still work from local event storage.

## 2. Solution Design

This repository uses Java 17, Spring Boot 3, Maven, H2, JPA, Bean Validation, Spring MVC, Resilience4j, Actuator, and Springdoc OpenAPI.

Key decisions:

- **Separate runtime and data ownership:** `event-gateway` and `account-service` are separate Maven modules, processes, ports, and H2 databases.
- **Idempotency:** Gateway checks `event_records.event_id` before calling Account Service. Account Service also has a unique `event_id` constraint so a retry after a timeout cannot double-apply a balance.
- **Out-of-order tolerance:** Gateway reads use `order by event_timestamp asc`; Account Service balance is stored as net applied credits minus debits.
- **Resiliency:** Gateway uses timeout, retry with exponential backoff, and a circuit breaker around Account Service REST calls.
- **Traceability:** Gateway creates or accepts `X-Trace-Id`; the REST client propagates it; both services add it to JSON logs through MDC.
- **Observability:** `/health`, Actuator `/actuator/metrics`, and custom Micrometer counters are exposed.
- **Runtime approach:** The services are started manually with Maven. Docker is intentionally not required for this submission.

Assumptions:

- Currency is a three-letter uppercase ISO-style code such as `USD`.
- A single account uses one currency. A transaction in a different currency returns `409 Conflict`.
- Gateway persists events only after Account Service successfully applies them. This avoids showing accepted events that did not affect balances.
- The public balance route is exposed through Gateway at `GET /accounts/{accountId}/balance` so clients do not need to call the internal service directly.

## 3. Project Structure

```text
event-ledger/
  pom.xml
  account-service/
    src/main/java/com/schwab/eventledger/account/
      controller/
      dto/
      exception/
      model/
      repository/
      service/
      config/
      util/
    src/main/resources/application.yml
    src/main/resources/schema.sql
    src/test/java/...
  event-gateway/
    src/main/java/com/schwab/eventledger/gateway/
      controller/
      dto/
      exception/
      model/
      repository/
      service/
      config/
      util/
    src/main/resources/application.yml
    src/main/resources/schema.sql
    src/test/java/...
  scripts/
    account-service-schema.sql
    event-gateway-schema.sql
```

## 4. Complete Source Code

The complete source code is checked into the module folders. Important entry points:

- Gateway: `event-gateway/src/main/java/com/schwab/eventledger/gateway/EventGatewayApplication.java`
- Gateway event API: `event-gateway/src/main/java/com/schwab/eventledger/gateway/controller/EventController.java`
- Gateway business logic: `event-gateway/src/main/java/com/schwab/eventledger/gateway/service/impl/EventServiceImpl.java`
- Gateway resilient client: `event-gateway/src/main/java/com/schwab/eventledger/gateway/service/impl/RestAccountClient.java`
- Account Service: `account-service/src/main/java/com/schwab/eventledger/account/AccountServiceApplication.java`
- Account API: `account-service/src/main/java/com/schwab/eventledger/account/controller/AccountController.java`
- Account business logic: `account-service/src/main/java/com/schwab/eventledger/account/service/impl/AccountServiceImpl.java`

## 5. Database Scripts

Each service loads its own H2 schema from `src/main/resources/schema.sql`.

Copies are also available for review:

- `scripts/event-gateway-schema.sql`
- `scripts/account-service-schema.sql`

## 6. Test Cases

Covered test scenarios:

- Gateway idempotency: duplicate `eventId` returns the original event and does not call Account Service again.
- Out-of-order event listing: `GET /events?account=...` returns events ordered by `eventTimestamp`.
- Account balance: credits minus debits with duplicate protection.
- Validation failures: bad payloads return `400` with meaningful errors.
- Resiliency behavior: Account Service failure returns `503` and does not persist the event.
- Graceful degradation: Gateway read endpoints continue to work when Account Service is unavailable.
- Trace propagation: Gateway REST client forwards `X-Trace-Id`.

Run tests:

```bash
mvn test
```

## 7. API Examples

Submit an event:

```bash
curl -i -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -H "X-Trace-Id: demo-trace-001" \
  -d '{
    "eventId": "evt-001",
    "accountId": "acct-123",
    "type": "CREDIT",
    "amount": 150.00,
    "currency": "USD",
    "eventTimestamp": "2026-05-15T14:02:11Z",
    "metadata": {
      "source": "mainframe-batch",
      "batchId": "B-9042"
    }
  }'
```

Sample response:

```json
{
  "eventId": "evt-001",
  "accountId": "acct-123",
  "type": "CREDIT",
  "amount": 150.00,
  "currency": "USD",
  "eventTimestamp": "2026-05-15T14:02:11Z",
  "metadata": {
    "source": "mainframe-batch",
    "batchId": "B-9042"
  },
  "status": "APPLIED",
  "createdAt": "2026-06-02T07:35:00Z",
  "duplicate": false
}
```

Duplicate submissions return `200 OK` with `"duplicate": true`.

Read events:

```bash
curl http://localhost:8080/events/evt-001
curl "http://localhost:8080/events?account=acct-123"
curl http://localhost:8080/accounts/acct-123/balance
```

Swagger UI:

- Gateway: `http://localhost:8080/swagger-ui.html`
- Account Service: `http://localhost:8081/swagger-ui.html`

## 8. Setup And Run

Prerequisites for local execution:

- Java 17
- Maven 3.9+

Run tests:

```bash
mvn test
```

Start Account Service in one terminal:

```bash
mvn -pl account-service spring-boot:run
```

Start Event Gateway in a second terminal:

```bash
mvn -pl event-gateway spring-boot:run
```

The Gateway uses `http://localhost:8081` as the default Account Service URL. To override it:

```bash
mvn -pl event-gateway spring-boot:run -Dspring-boot.run.jvmArguments="-DACCOUNT_SERVICE_BASE_URL=http://localhost:8081"
```

Health checks:

```bash
curl http://localhost:8080/health
curl http://localhost:8081/health
```

Metrics:

```bash
curl http://localhost:8080/actuator/metrics/gateway.events.accepted
curl http://localhost:8081/actuator/metrics/account.transactions.applied
```

## 9. Git Commands

Suggested commit flow:

```bash
git checkout -b codex/event-ledger-solution
git add pom.xml account-service event-gateway scripts README.md .gitignore
git commit -m "Set up Event Ledger multi-service Spring Boot project"
git commit -m "Implement account transaction processing and idempotent balance updates"
git commit -m "Implement gateway event ingestion with resiliency and trace propagation"
git commit -m "Add tests, Docker Compose, SQL scripts, and README"
```