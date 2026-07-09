# Event Ledger

Event Ledger is a Java/Spring Boot implementation of the take-home assessment. It contains two independently runnable services that communicate synchronously over REST:

- `event-gateway`: public API for event intake, validation, idempotency, event lookup, trace creation, metrics, and graceful degradation, backed by its own embedded H2 database.
- `account-service`: internal account ledger API for balances and transaction history, backed by its own embedded H2 database.

The services do not share state or a database. Each process owns a separate in-memory H2 database: `gatewaydb` for accepted event records and `accountdb` for account transactions.

## Architecture

```text
Client -> Event Gateway API -> Account Service
```

`POST /events` validates the transaction event, checks idempotency by `eventId`, calls the account service to apply the transaction, then records the accepted event locally in the gateway database. Duplicate submissions return the original event with `200 OK` and do not alter the account balance.

Out-of-order events are accepted. Event listings are sorted by `eventTimestamp`, and balances are computed by summing credits minus debits from persisted account-service transactions.

## API

Gateway:

- `POST /events`
- `GET /events/{id}`
- `GET /events?account={accountId}`
- `GET /accounts/{accountId}/balance`
- `GET /health`
- `GET /metrics`

Account Service:

- `POST /accounts/{accountId}/transactions`
- `GET /accounts/{accountId}/balance`
- `GET /accounts/{accountId}`
- `GET /health`
- `GET /metrics`

## Persistence

Both services use independent embedded H2 databases with Hibernate-managed schemas:

- Gateway H2 console: `http://localhost:8080/h2-console`
  - JDBC URL: `jdbc:h2:mem:gatewaydb`
  - User: `sa`
  - Password: blank
- Account Service H2 console: `http://localhost:8081/h2-console`
  - JDBC URL: `jdbc:h2:mem:accountdb`
  - User: `sa`
  - Password: blank

Use the exact JDBC URL shown above in each console. A different H2 in-memory URL opens a different empty database.

## Observability

Both services emit JSON logs with:

- `timestamp`
- `level`
- `service`
- `traceId`
- request path/status/duration fields

The gateway accepts an incoming `X-Trace-Id` or generates one, returns it in the response, and propagates it to the account service on downstream calls. Both services expose simple custom metrics at `/metrics`, including request counts by endpoint and error count.

## Resiliency Choice

The gateway uses timeout + retry with linear backoff and a simple circuit breaker for calls to the account service.

- Slow calls are bounded by HTTP connect/read timeouts.
- Transient failures are retried a limited number of times.
- Repeated account-service failures open the circuit temporarily, returning `503 Service Unavailable` quickly instead of tying up request threads.

When the account service is unavailable, `POST /events` and gateway balance proxy calls return `503` with a clear error. Local gateway reads, such as `GET /events/{id}` and `GET /events?account=...`, continue to work from the gateway database.

## Run With Docker Compose

```bash
docker compose up --build
```

Gateway: `http://localhost:8080`

Account Service: `http://localhost:8081`

## Run Locally

Prerequisites:

- Java 17
- Maven 3.9+

Terminal 1:

```bash
mvn -pl account-service spring-boot:run
```

Terminal 2:

```bash
mvn -pl event-gateway spring-boot:run
```

To point the gateway at a different account-service URL:

```bash
ACCOUNT_SERVICE_URL=http://localhost:8081 mvn -pl event-gateway spring-boot:run
```

## Submit an Event

```bash
curl -i -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -H "X-Trace-Id: demo-trace-1" \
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

## Run Tests

```bash
mvn test
```

The tests cover idempotency, validation, out-of-order ordering, balance calculation, account-service unavailability, circuit breaker behavior, trace propagation, H2-backed persistence, controller-level integration flows, and a real Gateway-to-Account Service integration flow over HTTP.