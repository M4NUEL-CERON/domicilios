# Domicilios

[![CI](https://github.com/M4NUEL-CERON/domicilios/actions/workflows/ci.yml/badge.svg)](https://github.com/M4NUEL-CERON/domicilios/actions/workflows/ci.yml)

Food orders between clients and restaurants, built as two small services:

- **pedidos-service** (Java 25, Spring Boot 4): users, restaurant menus and orders. Hexagonal architecture,
  PostgreSQL + Flyway, JWT security, a Redis cache for menus, and order events published to Kafka through a
  transactional outbox.
- **notificaciones-service** (TypeScript, NestJS 12): consumes the order events and keeps each user's
  notification history in MongoDB, idempotently.

A portfolio project: small on purpose, with tests at every layer and the trade-offs written down.

## Architecture

```mermaid
flowchart LR
    C([Client / restaurant]) -- "REST + JWT" --> P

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

## Run it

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
| GET | `/notificaciones` (port 3000) | logged in | My notification history |

Errors from pedidos-service are RFC 9457 problem details (`application/problem+json`): 400 with the failing
fields, 401, 403, 404, 409 for an invalid state change or a concurrent edit, 422 for a dish that is not on
the menu or is sold out.

## Tests

```bash
cd pedidos-service && mvn verify                  # 49 tests; PostgreSQL, Kafka and Redis in Testcontainers
cd notificaciones-service && npm ci && npm test   # 22 tests; MongoDB in Testcontainers
```

Both need Docker running. GitHub Actions runs both suites on every push.

What they cover: the state machine and permissions (unit), use cases with mocked ports (Mockito), the web
layer alone (MockMvc), the whole HTTP flow with real tokens, N+1 queries counted with Hibernate statistics,
optimistic locking, the outbox reaching a real Kafka once and in order, the menu cache (miss, hit, TTL,
invalidation, Redis down), and idempotent consumption with sequential and concurrent duplicates.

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
