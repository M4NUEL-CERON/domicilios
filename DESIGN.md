# Design notes

Why the system looks the way it does, and what would change on the way to **1 million orders a day**.
Nothing here was load-tested: the numbers are back-of-the-envelope estimates, written so the reasoning can be
checked.

## 1. The decisions already in the code

| Decision | Why | Cost |
|---|---|---|
| Hexagonal architecture in pedidos-service | Business rules (state machine, who may do what, menu pricing) are tested without Spring or a database; adapters can be swapped (Kafka today, another broker tomorrow) without touching the domain. | More types: ports, DTOs and JPA entities separate from the domain model. |
| Transactional outbox | Writing the order and publishing to Kafka are two systems; the outbox makes them one database transaction, so an order never exists without its event or the other way round. | At-least-once delivery: consumers must be idempotent. One more table that grows. |
| Kafka key = order id | All events of one order land in one partition, so consumers see `PedidoCreado` before `EstadoPedidoCambiado`. | One hot order cannot be spread out (never a problem at this size). |
| Idempotent consumer (upsert by `eventoId` + `usuarioId`, unique index) | Redelivery is normal with at-least-once; duplicates must change nothing, even when they arrive at the same time. | A unique index on a large collection. |
| Optimistic locking (`@Version`) | Two concurrent state changes on one order: the second gets a 409 instead of silently overwriting the first. | The client must retry on 409. |
| Menu cache-aside in Redis, TTL 10 min, invalidated after commit | Menus are read on every order and rarely change. Deleting after the commit (not before) stops a concurrent reader from putting the old menu back. The TTL bounds the damage if an invalidation is lost. | A narrow race remains: a reader that loaded the old row before the commit can write it to Redis after the delete; it stays stale until the TTL. Redis failures fall back to PostgreSQL. |
| Order lines copy the dish name and price | A later price change does not rewrite past orders, and the client never sends a price. | Data is duplicated on purpose. |
| Stateless JWT | Any instance can serve any request; no shared session store. | A token cannot be revoked before it expires (1 hour). |

## 2. Sizing 1 million orders a day

| Quantity | Estimate | Reasoning |
|---|---|---|
| Average order rate | ~12 orders/s | 1,000,000 / 86,400 s |
| Peak order rate | plan for ~100 orders/s | assume half the day's orders fall in ~4 hours of lunch and dinner (~35/s), with short spikes about 3× that |
| Events | ~4 per order → ~400 events/s at peak | created, confirmed, on the way, delivered |
| Reads | ~1,000 requests/s at peak | assume ~10 reads (menu views, order polling) per order placed |
| PostgreSQL growth | ~2–3 GB/day | an order with ~3 lines ≈ 0.5 KB with indexes; its ~4 outbox rows with JSON ≈ 2 KB. The outbox is most of it. |
| MongoDB growth | ~1 GB/day | ~5 notifications per order at ~200 bytes |

These rates are modest for one PostgreSQL primary and a small Kafka cluster. The work is in removing the
single points of failure and keeping the tables from growing forever, not in raw throughput.

## 3. What changes, in the order I would do it

### Housekeeping that is needed at any scale

1. **Outbox cleanup.** Delete published rows older than a few days, in batches, from a scheduled job, or
   partition `outbox_eventos` by day and drop whole partitions (cheaper than `DELETE`, no table bloat).
2. **Idempotency key on `POST /pedidos`.** Mobile clients retry on timeouts. The client sends an
   `Idempotency-Key` header; a table with a unique `(cliente_id, key)` stores the first response, and a retry
   gets that same response instead of a second order.
3. **Dead-letter topic** for events the consumer cannot parse, plus an alert on it.
4. **Observability:** outbox lag (oldest unpublished event), consumer lag per partition, cache hit ratio,
   p95/p99 latency per endpoint, 409 and 422 rates.
5. **RS256 tokens:** the private key only in pedidos-service; other services verify with the public key.
6. **Notification retention:** a MongoDB TTL index on `creadaEn` (e.g. 90 days).

### Horizontal scaling

- **Stateless services behind a load balancer.** Both services already keep no session; add instances by CPU.
- **Database connections:** many instances × a HikariCP pool each can exhaust PostgreSQL. Size pools small
  (about 10 per instance) and put PgBouncer in front when the instance count grows.
- **The outbox relay with several instances.** `FOR UPDATE SKIP LOCKED` already lets instances share the work
  without publishing a row twice, but two instances can take two events of the same order in different
  batches and publish them out of order. Options: run the relay as a single leader (simple, enough for
  ~400 events/s), make each instance own a set of orders (`hash(agregado_id) % N`), or replace the relay with
  change data capture (Debezium reading PostgreSQL's WAL, which keeps commit order).

### Reads: replicas and the cache

- **Read replicas** for `GET /pedidos` lists and menus on a cache miss. Replicas lag, so a client that just
  created an order may not see it there: read by id from the primary, or route a user's reads to the primary
  for a few seconds after a write (read-your-writes).
- **Cache stampede:** when a popular restaurant's menu expires, many requests miss at once and all hit the
  database. Add jitter to the TTL, and let one request rebuild the entry while the rest wait or get the old
  copy (a short Redis lock, `SET NX`).
- **Redis down at peak:** the fallback to PostgreSQL is right for a blip, but at peak it moves all menu reads
  to the database. A circuit breaker (Resilience4j) stops trying Redis for a while, and the replicas absorb
  the reads.

### Kafka partitions

- Partitions are the ceiling on consumer parallelism in one group: 3 partitions means at most 3 useful
  notificaciones-service instances. For this load 12–24 partitions leave room to grow.
- Choose the count early: adding partitions changes which partition a key maps to, so events of an order in
  flight can be reordered during the change, and partitions can never be removed.
- Replication factor 3 with `min.insync.replicas=2`, together with the producer's `acks=all` (already set), so
  a confirmed event survives losing one broker.

### Rate limiting

- At the gateway (or a filter backed by Redis so all instances share the counters), token bucket per user:
  e.g. 10 orders/minute per client, answered with 429 and `Retry-After`.
- Per IP and per email on `/auth/login`, against password guessing.

### Eventual consistency, said out loud

- pedidos-service is the source of truth for an order's state. Notifications arrive later (normally under a
  second or two; longer if Kafka or the consumer is behind). The UI shows the state from pedidos-service and
  treats notifications as a feed, never as the state.
- A cached menu can be up to one TTL old in the rare race described above; the price the order stores is the
  one the client was charged, so the outcome is consistent even when slightly stale.

## 4. What I would not do yet

- **Sharding PostgreSQL.** ~100 writes/s at peak fits one primary with room to spare; partitioning tables by
  date gives the maintenance benefits without the cross-shard problems.
- **More services.** Users, menus and orders share a database and a transaction today, which is what keeps
  pricing and ordering simple. Split only when a team or a scaling need asks for it.
- **Exactly-once end to end.** Idempotent consumers give the same visible result for far less complexity.
- **Multi-region.** A lot of cost and consistency work, for an availability need that has not been stated.
