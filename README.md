# Domicilios

[![CI](https://github.com/M4NUEL-CERON/domicilios/actions/workflows/ci.yml/badge.svg)](https://github.com/M4NUEL-CERON/domicilios/actions/workflows/ci.yml)

![Domicilios at a glance: the restaurant panel calls pedidos-service, which publishes order events to Kafka for notificaciones-service; stack chips below](docs/preview.jpg)

Food orders between clients and restaurants: three small services and a restaurant panel.

- **pedidos-service** (Java 25, Spring Boot 4): users, restaurant menus and orders. Hexagonal architecture,
  PostgreSQL + Flyway, JWT security, a Redis cache for menus, and order events published to Kafka through a
  transactional outbox.
- **seguimiento-service** (Java 25, Spring WebFlux): the courier's live location. Reactive end to end:
  WebFlux, R2DBC to PostgreSQL, WebClient to pedidos-service with the caller's own token, and Server-Sent
  Events so the client sees each new position as it arrives.
- **notificaciones-service** (TypeScript, NestJS 12): consumes the order events and keeps each user's
  notification history in MongoDB, idempotently.
- **panel-restaurante** (Angular 22): the restaurant logs in, sees its orders and moves them along.

It runs locally with Docker Compose (Kafka, Redis). It is also prepared for Google Cloud (Cloud Run, Cloud SQL,
Pub/Sub, Firebase Hosting) through a Spring profile, but it is not deployed there: Cloud SQL costs money.

A portfolio project: small on purpose, with tests at every layer and the trade-offs written down.

## Architecture

```mermaid
flowchart LR
    C([Client]) -- "REST + JWT" --> P
    UI([panel-restaurante<br/>Angular]) -- "REST + JWT" --> P

    subgraph P [pedidos-service]
        direction TB
        REST[REST adapters] --> APP[Use cases]
        APP --> DOM[Domain]
        APP --> JPA[JPA adapter]
        APP --> CACHE[Menu adapter]
        APP --> OUT[Outbox adapter]
        RELAY[Outbox relay]
    end

    JPA --> PG[(PostgreSQL)]
    OUT -- "same transaction" --> PG
    CACHE -- "cache-aside" --> R[(Redis)]
    CACHE -- "on a miss" --> PG
    RELAY -- "pending events" --> PG
    RELAY -- "key = order id" --> K{{Kafka<br/>pedidos.eventos}}

    K --> N[notificaciones-service]
    N -- "upsert by event + user" --> M[(MongoDB)]
    C -- "GET /notificaciones + JWT" --> N
```

How an order travels:

1. The client sends `POST /pedidos` with dish ids and quantities. Names and prices come from the restaurant's
   menu (read through Redis), never from the client.
2. The order and its `PedidoCreado` event are written in **one** PostgreSQL transaction (outbox table).
3. The outbox relay publishes pending events to Kafka every second, waits for the broker's ack, then marks
   them as published. Delivery is at-least-once.
4. notificaciones-service writes one notification per event and user with an upsert keyed by
   `(eventoId, usuarioId)`, so a redelivered event changes nothing.
5. The restaurant moves the order `CONFIRMADO → EN_CAMINO → ENTREGADO`; each change goes the same way.

Inside pedidos-service the domain (`domain/`) is plain Java: no Spring, JPA or Jackson imports. It knows the
state machine and who may do what. The application layer (`application/`) holds the use cases and the ports;
`infrastructure/` holds the adapters (REST, JPA, Redis, outbox, Kafka, security).

```
pedidos-service/src/main/java/com/manuelceron/pedidos/
├── domain/          Pedido, EstadoPedido, Producto, EventoPedido, domain exceptions
├── application/     ports in (use cases) and out (repository, menu, events), services
└── infrastructure/  adapter/in/rest, adapter/out/{persistence,catalogo,outbox,kafka}, security, config
```

## On Google Cloud (prepared, not deployed)

```mermaid
flowchart LR
    B([Browser]) --> FH[Firebase Hosting<br/>Angular panel]
    FH -- "/auth, /pedidos<br/>rewrite, same origin" --> CR[Cloud Run<br/>pedidos-service<br/>profile gcp, 0-1 instances]
    CR -- "Java connector + IAM" --> SQL[(Cloud SQL<br/>PostgreSQL)]
    CR -- "ordering key = order id" --> PS{{Pub/Sub<br/>pedidos-eventos}}
    SM[Secret Manager<br/>DB password, JWT key] -. "env at startup" .-> CR
    GH[GitHub Actions] -- "Workload Identity Federation<br/>no JSON key" --> CR
    GH --> FH
```

The same image is meant for both places. With `SPRING_PROFILES_ACTIVE=gcp`:

- the outbox relay publishes through `PubSubPublicadorEventos` instead of `KafkaPublicadorEventos`. Both
  implement the `PublicadorEventos` port, so the domain, the use cases and the outbox did not change;
- the menu cache is off (no Memorystore, the most expensive piece), and menus are read from PostgreSQL;
- the database is Cloud SQL through Google's Java connector, authorized by the service's own identity.

notificaciones-service is not part of the GCP setup: it would need a Pub/Sub consumer and a hosted MongoDB.
A pull subscription (`pedidos-eventos-demo`) shows the events during a demo.

Deploying, cheapest settings first (scripts in [`infra/gcp`](infra/gcp)):

1. `00-proyecto-y-presupuesto.sh`: project, billing link and a **budget alert** (50/90/100 %), before
   anything that costs money.
2. `01-recursos.sh`: Cloud SQL `db-f1-micro` on HDD without backups, Pub/Sub, Artifact Registry keeping 2
   images, secrets generated straight into Secret Manager, least-privilege service accounts, and a Workload
   Identity pool that only trusts this repository's `main` branch.
3. `firebase projects:addfirebase <project>`, then `02-variables-github.sh`. From then on every push to `main`
   that passes the tests deploys the API to Cloud Run and the panel to Firebase Hosting.
4. Between demos, `apagar.sh` stops the database (Cloud Run is already at zero). At the end, `borrar-todo.sh`
   deletes the project, the budget and the GitHub variables.

Rough monthly cost with the database on all the time: Cloud SQL ≈ 8–9 USD (instance + 10 GB HDD); Cloud Run,
Pub/Sub, Secret Manager, Artifact Registry and Firebase Hosting stay within their free tiers for a demo.
Approximate list prices; check the pricing calculator.

## Run it locally

Needs Docker.

```bash
echo "JWT_SECRET=$(openssl rand -base64 32)" > .env
docker compose up --build
```

pedidos-service listens on `localhost:8080` and notificaciones-service on `localhost:3000` (change them with
`PEDIDOS_PORT` / `NOTIFICACIONES_PORT` if those ports are taken).

A short walk through it:

```bash
P=http://localhost:8080
json='Content-Type: application/json'

curl -s $P/auth/registro -H "$json" -d '{"email":"resto@ej.com","password":"clave-segura-1","rol":"RESTAURANTE"}'
curl -s $P/auth/registro -H "$json" -d '{"email":"ana@ej.com","password":"clave-segura-1","rol":"CLIENTE"}'
TR=$(curl -s $P/auth/login -H "$json" -d '{"email":"resto@ej.com","password":"clave-segura-1"}' | jq -r .token)
TC=$(curl -s $P/auth/login -H "$json" -d '{"email":"ana@ej.com","password":"clave-segura-1"}' | jq -r .token)

# the restaurant adds a dish (keep the ids it returns)
curl -s $P/productos -H "Authorization: Bearer $TR" -H "$json" -d '{"nombre":"Ajiaco","precio":28000}'

# the client orders it
curl -s $P/pedidos -H "Authorization: Bearer $TC" -H "$json" \
  -d '{"restauranteId":"<restaurant id>","items":[{"productoId":"<dish id>","cantidad":2}]}'

# the restaurant confirms; a second later the client has two notifications
curl -s -X PATCH $P/pedidos/<order id>/estado -H "Authorization: Bearer $TR" -H "$json" -d '{"estado":"CONFIRMADO"}'
curl -s localhost:3000/notificaciones -H "Authorization: Bearer $TC"
```

The panel: `cd panel-restaurante && npm ci && npm start`, then http://localhost:4200 with the restaurant's
account. `ng serve` proxies `/auth` and `/pedidos` to `localhost:8080`, so there is no CORS.

## API

| Method | Path | Who | What |
|---|---|---|---|
| POST | `/auth/registro` | anyone | Create a user (`CLIENTE` or `RESTAURANTE`) |
| POST | `/auth/login` | anyone | Get a JWT (1 hour) |
| GET | `/restaurantes/{id}/productos` | logged in | A restaurant's menu (cached) |
| POST | `/productos` | restaurant | Add a dish to its own menu |
| PUT | `/productos/{id}` | the dish's restaurant | Edit name, price, availability |
| POST | `/pedidos` | client | Order dishes of one restaurant |
| GET | `/pedidos` | logged in | My orders (as client or as restaurant) |
| GET | `/pedidos/{id}` | the order's client or restaurant | One order (404 for anyone else) |
| PATCH | `/pedidos/{id}/estado` | client or restaurant, per state | Move the order |
| POST | `/pedidos/{id}/ubicaciones` (port 8081) | the order's restaurant | Report where the courier is (order must be `EN_CAMINO`) |
| GET | `/pedidos/{id}/ubicaciones` (port 8081) | the order's client or restaurant | `text/event-stream`: last location, then each new one |
| GET | `/notificaciones` (port 3000) | logged in | My notification history |

Errors from pedidos-service are RFC 9457 problem details (`application/problem+json`): 400 with the failing
fields, 401, 403, 404, 409 for an invalid state change or a concurrent edit, 422 for a dish that is not on
the menu or is sold out.

## Tests

```bash
cd pedidos-service && mvn verify                  # 51 tests; PostgreSQL, Kafka, Redis and the Pub/Sub emulator in Testcontainers
cd seguimiento-service && mvn verify              # 18 tests; H2 in memory through R2DBC, no Docker
cd notificaciones-service && npm ci && npm test   # 22 tests; MongoDB in Testcontainers
cd panel-restaurante && npm ci && npx ng test --watch=false   # 8 tests; Vitest
```

pedidos-service and notificaciones-service need Docker running. GitHub Actions runs the four suites on every
push.

What they cover: the state machine and permissions (unit), use cases with mocked ports (Mockito), the web
layer alone (MockMvc), the whole HTTP flow with real tokens, N+1 queries counted with Hibernate statistics,
optimistic locking, the outbox reaching a real Kafka once and in order, the menu cache (miss, hit, TTL,
invalidation, Redis down), Pub/Sub ordering and recovery after a failed publish, idempotent consumption with
sequential and concurrent duplicates, and in the panel the HTTP service with its interceptor and the orders
screen.

### seguimiento-service: why reactive, and how

A follower keeps an HTTP connection open for the whole delivery. With one thread per request (Spring MVC)
that is one blocked thread per client watching a map; with WebFlux a few event-loop threads serve all of them.
That only holds if nothing blocks, so the database is reached through R2DBC, not JDBC, and pedidos-service
through WebClient, not RestTemplate.

- **Access stays in pedidos-service.** Before saving or streaming, the service calls `GET /pedidos/{id}` with
  the caller's own bearer token, read from the Reactor context (`ReactiveSecurityContextHolder`), not from a
  `ThreadLocal`: one request may run on several threads. A 404 or 403 there is the answer here too.
- **Fail closed.** pedidos-service gets 2 seconds and one retry on a transient error (never on a 404/403);
  after that the answer is 503, not "allowed".
- **Saved before shown.** A location is published to followers only after the database confirmed it.
- **Errors before the stream.** The access check returns a `Mono` first, so a 404/403 leaves as problem+json
  instead of breaking an event stream that already started.
- **Idle connections survive.** A `:latido` comment every 15 seconds keeps proxies from closing the stream.
- **Tests:** domain rules, the use cases with `StepVerifier`, the WebClient adapter against a stub
  `ExchangeFunction` (token forwarded, 404/403 not retried, one retry then 503, timeout), and the whole HTTP
  flow with `WebTestClient` including the SSE stream.

## Decisions and known limits

Design notes and how this would grow to a million orders a day: [DESIGN.md](DESIGN.md).

Shortcuts taken on purpose:

- Anyone can sign up as a restaurant; a real product would verify restaurants first.
- Both services verify tokens with one shared HS256 key, so either could forge them. RS256 (private key only
  in pedidos-service) removes that.
- No refresh tokens; a token lives one hour.
- Malformed events are logged and skipped; there is no dead-letter topic.
- Published outbox rows are never deleted.
- `POST /pedidos` has no idempotency key: a retried request creates a second order.
- notificaciones-service answers 401 with NestJS's default JSON, not RFC 9457.
- seguimiento-service keeps the live feed in memory (a Reactor `Sinks.Many`), so it runs as one instance; with
  several, the feed would go through Redis Pub/Sub. A location saved while a follower is connecting can be
  skipped (the next one arrives seconds later). Its schema is a `schema.sql`, not Flyway.
- The panel keeps the token in `sessionStorage` (readable by scripts on the page) and does not update by
  itself: the restaurant presses "Actualizar".
