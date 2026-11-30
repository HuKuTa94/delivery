# Delivery

Courier-delivery microservice (pet project):
- turns confirmed baskets into orders;
- dispatches each order to the nearest free courier;
- moves couriers across a 10×10 city grid until they deliver;
- publishes order status changes to Kafka.

Stack: Kotlin 2.4 / JVM 21, Spring Boot 3.5 (adapters only), Arrow, PostgreSQL + Liquibase (Spring Data JPA or Ktorm),
Kafka (Protobuf), gRPC, Kotest + Testcontainers + ArchUnit, Gatling, Kotlin/JS UI.

## Simplifications

- An assigned order is with its courier at once: no trip to pick it up.
- Couriers carry no cargo: one order at a time.
- The application moves the couriers itself, one step per second; there is no tracking of real couriers.
- Each run of assignment or movement loads all orders and couriers in the statuses it works on, with no paging or
  limit. Fine for a demo; at real volumes it means memory pressure and long transactions.

## Architecture

- **Hexagonal (ports & adapters)**:
  - `api`: driving adapters: REST `/api/v1`, Kafka consumer, schedulers.
  - `bootstrap`: composition root, wires plain core classes with explicit `@Bean`s.
  - `core/domain`: aggregates, value objects, domain events, business rules. No frameworks.
  - `core/application`: use cases, ports (output interfaces), queries (CQRS read side), event handlers.
  - `infrastructure`: driven adapters: persistence (JPA / Ktorm / in-memory, picked by `delivery.orm`), Kafka
    producer, gRPC Geo client.
- **DDD**: aggregates `Order` and `Courier`, value object `Location`, business rules as domain services.
- **Errors as values**: expected failures are typed errors in Arrow `Either`, not exceptions.
- **Inbox / outbox**: incoming events are stored before processing, domain events are stored in the same transaction
  as the state change; relay jobs process both later, so no event is lost.
- **Enforced layering**: ArchUnit (`backend/tests/architecture`) fails the build on a wrong dependency.

## Core

Domain:
- `Location`: point `(x, y)` on the grid, `1..10`, Manhattan distance.
- `Courier`: transport, location, status `FREE` / `BUSY`. Speed (grid units per step): pedestrian 1, bicycle 2,
  car 3, drone 4.
- `Order`: id = basket id, location, status `CREATED → ASSIGNED → COMPLETED`.

Order assignment (`AssignCourierToOrderUseCase`, every 2 s):
- reads `CREATED` orders and `FREE` couriers;
- `DispatchOrderToCourierBusinessRule`: picks the free courier with the least time to the order (distance / speed);
- courier → `BUSY`, order → `ASSIGNED`, `OrderAssignedEvent` → outbox.

Courier movement (`MoveCouriersUseCase`, every 1 s):
- reads `BUSY` couriers with their `ASSIGNED` orders;
- each courier makes one step toward its order: up to `speed` units, along Y first, the rest along X;
- `CompleteOrderBusinessRule`: courier at the order location → order `COMPLETED`, courier `FREE`,
  `OrderCompletedEvent` → outbox.

Concurrency:
- each run is one atomic block (`AtomicOperatorPort`);
- every scheduled job has its own single-thread scheduler, so it never overlaps itself;
- jobs don't share rows: assignment changes free couriers + created orders, movement changes busy couriers + assigned
  orders;
- across instances `JobLockPort` (Postgres advisory lock + last start time) lets one instance run a job at a time;
  movement runs at most once per `delivery.courier-movement.min-interval`, so extra instances don't speed couriers up.

## Main scenario

1. `basket.confirmed` Kafka event (or `POST /api/v1/orders/`) → stored in the inbox, duplicates ignored.
2. Inbox relay → `CreateOrderUseCase`: location of the street from the Geo service (gRPC; random stub by default) →
   order `CREATED`.
3. Assignment job → nearest free courier: order `ASSIGNED`, courier `BUSY`.
4. Movement job → the courier steps toward the order every second.
5. Courier reaches the order → order `COMPLETED`, courier `FREE` at the order location.
6. Outbox relay → Kafka `order.status.changed` (Protobuf): `Assigned`, then `Completed`.

Covered end to end by `OrderDeliveryE2ETest` (`make test-e2e`).

## Run

```bash
make run        # dev stand in Docker: API :8080, UI http://localhost:8086
make test       # Detekt, unit tests, *IT (needs Docker)
make test-e2e   # e2e on a clean test stand;
```
