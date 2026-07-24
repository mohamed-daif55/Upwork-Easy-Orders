# Easy Orders — Order Management & Fulfillment API

[![CI](https://github.com/mohamed-daif55/Easy-Orders/actions/workflows/ci.yml/badge.svg)](https://github.com/mohamed-daif55/Easy-Orders/actions/workflows/ci.yml)

A backend REST API for running a small e‑commerce order pipeline: customers register, browse products, place orders, pay for them, and track status in real time; admins manage the catalog, inventory, order fulfillment, and reporting. The whole thing is built around **safe concurrency** (no overselling, no double‑charging) and a complete **audit trail** of who changed what.

---

## Why this is production-shaped

- **Atomic inventory under concurrency** — conditional SQL reserve/release/fulfill updates; covered by `OrderConcurrencyIntegrationTest`.
- **Idempotent async payments** — same `idempotencyKey` never charges twice; gateway is pluggable (bundled simulator).
- **After-commit domain events** — order/payment/inventory events drive in-app notifications and SSE pushes only after the DB commit succeeds.
- **Schema discipline** — Flyway migrations + Hibernate `ddl-auto: validate`.
- **Test pyramid** — unit, `@WebMvcTest` controller slices, and full Spring Boot integration tests (including concurrency).

```mermaid
flowchart LR
  Client[Client] --> API[Controllers]
  API --> Svc[Services]
  Svc --> Inv[Atomic_inventory_SQL]
  Svc --> Pay[Idempotent_payments]
  Svc --> Evt[After_commit_events]
  Evt --> Notif[In_app_notifications]
  Evt --> SSE[SSE_streams]
  Svc --> Audit[Audit_logs]
```

---

## What this project does

At its core, Easy Orders models the lifecycle of an order from `PENDING → PAID → FULFILLED` (or `CANCELLED`) while keeping inventory and payments consistent even under heavy concurrent load.

### Key features

- **Authentication & authorization** — JWT‑based login with two roles (`CUSTOMER`, `ADMIN`) enforced via Spring Security and method‑level `@PreAuthorize`. Public registration always creates `CUSTOMER`; the admin account is bootstrapped on startup.
- **Product catalog** — paginated listing with category filtering; admins create and update products.
- **Inventory management** — stock is reserved when an order is placed, released on cancel, and deducted on payment. Updates are **atomic** to prevent race conditions and overselling.
- **Order processing** — place, view, list, and cancel orders. Customers see only their own orders; admins see all.
- **Payments** — idempotent payment initiation (same `idempotencyKey` never charges twice), asynchronous processing, and a simulated payment gateway.
- **Admin tooling** — update order status, low‑stock alerts, and a daily sales report.
- **Audit logging** — every meaningful change is recorded with the actor, old/new values, and a `correlationId` that groups all field changes from a single request.
- **In-app notifications** — notification rows + live SSE pushes on key events (order placed, paid, fulfilled, etc.). Delivery uses a pluggable `NotificationSender` (default: structured logging — no email/SMS provider wired).
- **Real‑time updates (SSE)** — live Server‑Sent Event streams for order status, inventory, and notifications, so clients update instantly without polling.
- **API documentation** — interactive Swagger UI out of the box.

### Tech stack

| Area | Technology |
|------|------------|
| Language | Java 17 |
| Framework | Spring Boot 4.1.0 (Web MVC, Data JPA, Security, Validation, Actuator) |
| Database | MySQL 8 |
| Migrations | Flyway |
| Auth | JWT (jjwt 0.12.x) |
| Docs | springdoc‑openapi (Swagger UI) |
| Build | Maven (wrapper included) |
| Containers | Docker Compose (MySQL + API) |
| Tests | JUnit 5, Spring Security Test, H2 (test slices) |

---

## Entity Relationship Diagram

![Easy Orders ER Diagram](docs/erd.png)

**How the tables relate:**

- A **USER** *places* many **ORDERS** and *receives* many **NOTIFICATIONS**.
- An **ORDER** *contains* many **ORDER_ITEMS** and is *paid by* one or more **PAYMENTS**.
- A **PRODUCT** is *ordered in* many **ORDER_ITEMS** and *has stock* tracked in one **INVENTORY** row.
- **AUDIT_LOGS** records changes across entities (entity type + id, actor, old/new value, correlation id).

> `version` columns on `users`, `orders`, `products`, `inventory`, and `payments` power **optimistic locking**; `inventory.reserved_quantity` plus atomic SQL updates prevent overselling.

---

## Getting started

### Option A — Docker Compose (recommended)

**Prerequisites:** Docker Desktop (or Docker Engine + Compose plugin).

```bash
git clone https://github.com/mohamed-daif55/Easy-Orders.git
cd Easy-Orders
docker compose up --build
```

The API starts on **http://localhost:8080**. A bootstrap admin is created automatically:

| Field | Default |
|-------|---------|
| Email | `admin@example.com` |
| Password | `password123` |

Override with `ADMIN_EMAIL` / `ADMIN_PASSWORD` in `docker-compose.yml` or your environment.

### Option B — Local MySQL + Maven

**Prerequisites:**

- **Java 17** (JDK) — `java -version` should report 17.x
- **MySQL 8** running locally (or reachable over the network)
- **Git**
- Maven is **not** required globally — the project ships with the Maven Wrapper (`./mvnw`).

#### 1. Clone the repository

```bash
git clone https://github.com/mohamed-daif55/Easy-Orders.git
cd Easy-Orders
```

> If the project lives in a subfolder after cloning, `cd` into the folder that contains `pom.xml` and `mvnw`.

#### 2. Set up the database

You only need a running MySQL server and a user that can create a schema. The app will **create the database automatically** (`createDatabaseIfNotExist=true`) and Flyway will build all tables on first start.

The defaults (see `src/main/resources/application.yml`) are:

| Setting | Default |
|---------|---------|
| Host/Port | `localhost:3306` |
| Database | `easy_orders` |
| Username | `root` |
| Password | `root` |

If your MySQL credentials differ, override them with environment variables (next step) — no code changes needed.

#### 3. Configure environment variables (optional)

All settings have sensible defaults (see `src/main/resources/application.yml`), so you only need to override what differs on your machine. The repo ships a template at [`.env.example`](.env.example) listing every supported variable.

Copy it and edit your local values (your `.env.local` is git‑ignored, so secrets never get committed):

```bash
cp .env.example .env.local
```

Spring Boot does **not** read `.env` files automatically — load them into your shell before starting the app:

```bash
set -a; source .env.local; set +a
```

Or just export the ones you care about directly:

```bash
export DB_PASSWORD="your-db-password"
export JWT_SECRET="a-long-random-secret-at-least-256-bits-long-for-hs256"
export SPRING_PROFILES_ACTIVE="dev"   # dev (default) or prod
export ADMIN_EMAIL="admin@example.com"
export ADMIN_PASSWORD="password123"
```

> For any real deployment, **always** set your own `JWT_SECRET` (at least 256 bits for HS256) and change the bootstrap admin password.

#### 4. Run the application

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

The API starts on **http://localhost:8080**.

### Verify it's up

- Health check: <http://localhost:8080/actuator/health>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/api-docs>

### One-command demo script

With the API running:

```bash
chmod +x scripts/demo.sh
./scripts/demo.sh
```

### Build a runnable JAR (optional)

```bash
./mvnw clean package
java -jar target/order-0.0.1-SNAPSHOT.jar
```

### Run the tests

```bash
./mvnw test
```

Tests run against an in‑memory H2 database with the `test` profile, so they need no external MySQL.

---

## API overview

Base path: `/api/v1`. All endpoints except registration and login require a `Authorization: Bearer <token>` header.

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/auth/login` | Public | Login, returns a JWT |
| POST | `/users` | Public | Register a new **customer** (role is always `CUSTOMER`) |
| GET | `/users/{id}` | Authenticated | Get a user profile |
| PUT | `/users/{id}` | Owner/Admin | Update a user profile |
| GET | `/products` | Authenticated | List products (paginated, `?category=`) |
| GET | `/products/{id}` | Authenticated | Product details |
| GET | `/products/{id}/inventory` | Authenticated | Current stock for a product |
| POST | `/products` | Admin | Create a product |
| PUT | `/products/{id}` | Admin | Update a product |
| POST | `/orders` | Authenticated | Place an order (reserves stock) |
| GET | `/orders` | Authenticated | List orders (own; all for admins) |
| GET | `/orders/{id}` | Owner/Admin | Order details |
| GET | `/orders/{id}/status` | Owner/Admin | Order status |
| PUT | `/orders/{id}/cancel` | Owner/Admin | Cancel order (releases stock) |
| POST | `/orders/{orderId}/payments` | Owner | Initiate payment (idempotent) |
| GET | `/orders/{orderId}/payments/{paymentId}` | Owner/Admin | Payment status |
| PUT | `/admin/orders/{id}/status` | Admin | Update order status |
| GET | `/admin/orders` | Admin | List all orders |
| GET | `/admin/inventory/low-stock` | Admin | Low‑stock alert |
| GET | `/admin/reports/daily` | Admin | Daily sales report (`?date=`) |
| GET | `/audit/{entityType}/{entityId}` | Admin | Audit logs for an entity |
| GET | `/notifications` | Authenticated | Your notifications |
| GET | `/orders/{id}/status/stream` | Owner/Admin | **SSE** live order status |
| GET | `/products/{id}/inventory/stream` | Authenticated | **SSE** live inventory |
| GET | `/notifications/stream` | Authenticated | **SSE** live notifications |

---

## Happy‑path walkthrough (end‑to‑end)

This scenario takes you from zero to a fully fulfilled, paid order. You can run it with `curl` (below), `./scripts/demo.sh`, or click through it in Swagger UI. It uses two actors: the **bootstrap admin** (manages catalog/fulfillment) and a **customer** (buys).

> Tip: in Swagger UI, call `/auth/login`, copy the returned `token`, click **Authorize** (top‑right), paste `Bearer <token>`, and every subsequent call is authenticated.

### Step 1 — Log in as admin and register a customer

```bash
# Admin is created on first startup (see ADMIN_EMAIL / ADMIN_PASSWORD)
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"password123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

# Customer — public registration always creates CUSTOMER (role cannot be self-assigned)
curl -s -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"name":"Demo Customer","email":"customer@example.com","password":"password123"}'

CUSTOMER_TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"customer@example.com","password":"password123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
```

### Step 2 — Admin creates a product (with starting stock)

```bash
curl -s -X POST http://localhost:8080/api/v1/products \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
        "name":"Wireless Headphones",
        "description":"Noise-cancelling over-ear",
        "sku":"SKU-HP-001",
        "price":49.99,
        "category":"Electronics",
        "initialQuantity":50
      }'
```

Note the returned product `id` (assume `1`). Stock is now 50 available, 0 reserved.

### Step 3 — Customer browses the catalog and checks stock

```bash
curl -s http://localhost:8080/api/v1/products \
  -H "Authorization: Bearer $CUSTOMER_TOKEN"

curl -s http://localhost:8080/api/v1/products/1/inventory \
  -H "Authorization: Bearer $CUSTOMER_TOKEN"
```

### Step 4 — Customer places an order

```bash
curl -s -X POST http://localhost:8080/api/v1/orders \
  -H "Authorization: Bearer $CUSTOMER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "items": [ { "productId": 1, "quantity": 2 } ] }'
```

The order is created with status `PENDING` and **2 units are reserved** (available drops to 48). Note the order `id` (assume `1`).

### Step 5 — Customer pays for the order (idempotent)

```bash
curl -s -X POST http://localhost:8080/api/v1/orders/1/payments \
  -H "Authorization: Bearer $CUSTOMER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "idempotencyKey": "order-1-attempt-1", "paymentMethod": "WALLET" }'
```

Payment is processed asynchronously. The `idempotencyKey` guarantees that retrying this exact call never double‑charges. Once it completes, the order becomes `PAID` and the 2 reserved units are **deducted** from real stock.

> The bundled gateway is simulated: `WALLET`/`BANK_TRANSFER` always succeed, and `CARD` succeeds unless the `idempotencyKey` contains the word `decline` (handy for testing failure paths).

### Step 6 — Track status (poll or stream)

```bash
# One-off check
curl -s http://localhost:8080/api/v1/orders/1/status \
  -H "Authorization: Bearer $CUSTOMER_TOKEN"

# Or watch it live via SSE (stays open and pushes updates)
curl -N http://localhost:8080/api/v1/orders/1/status/stream \
  -H "Authorization: Bearer $CUSTOMER_TOKEN"
```

### Step 7 — Admin fulfills the order

```bash
curl -s -X PUT http://localhost:8080/api/v1/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "status": "FULFILLED" }'
```

The order is now `FULFILLED`. If you kept the SSE stream from Step 6 open, you'll see the `PAID → FULFILLED` transition arrive instantly.

### Step 8 — Admin reviews the trail and reports

```bash
# Audit history for the order
curl -s http://localhost:8080/api/v1/audit/ORDER/1 \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# Today's sales report
curl -s http://localhost:8080/api/v1/admin/reports/daily \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# Low-stock watch
curl -s http://localhost:8080/api/v1/admin/inventory/low-stock \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

### Step 9 — Customer sees their notifications

```bash
curl -s http://localhost:8080/api/v1/notifications \
  -H "Authorization: Bearer $CUSTOMER_TOKEN"
```

You should see in-app notifications for the order being placed, paid, and fulfilled (delivery is logged via `LoggingNotificationSender`).

**Alternate path — cancellation:** if instead of paying the customer calls
`PUT /api/v1/orders/1/cancel`, the order becomes `CANCELLED` and the reserved
stock is released back to available.

---

## Real‑time streams (SSE)

Three endpoints push live updates as `text/event-stream`. Each event is wrapped in a small envelope:

```json
{ "type": "ORDER_STATUS", "timestamp": "2026-06-29T20:00:00Z", "payload": { "orderId": 1, "oldStatus": "PAID", "newStatus": "FULFILLED" } }
```

| Stream | Endpoint | Event types |
|--------|----------|-------------|
| Order status | `GET /api/v1/orders/{id}/status/stream` | `ORDER_STATUS`, `HEARTBEAT` |
| Inventory | `GET /api/v1/products/{id}/inventory/stream` | `INVENTORY`, `HEARTBEAT` |
| Notifications | `GET /api/v1/notifications/stream` | `NOTIFICATION`, `HEARTBEAT` |

On connect you immediately receive the current state, then live updates as they happen. A `HEARTBEAT` is sent every 30s to keep the connection alive.

Browser example:

```js
const es = new EventSource("/api/v1/orders/1/status/stream");
es.addEventListener("ORDER_STATUS", (e) => console.log(JSON.parse(e.data)));
```

> Note: `EventSource` can't set headers. Behind a browser, put the JWT in a cookie/proxy, or use a fetch‑based SSE client that supports the `Authorization` header (which is why `curl -N -H "Authorization: ..."` works for testing).

---

## Configuration reference

| Variable | Default | Purpose |
|----------|---------|---------|
| `SPRING_PROFILES_ACTIVE` | `dev` | Active profile (`dev` or `prod`) |
| `DB_URL` | `jdbc:mysql://localhost:3306/easy_orders?...` | JDBC URL |
| `DB_USERNAME` | `root` | DB user |
| `DB_PASSWORD` | `root` | DB password |
| `JWT_SECRET` | dev placeholder | HMAC signing key (set your own!) |
| `JWT_EXPIRATION_MS` | `86400000` | Token lifetime (ms) |
| `LOW_STOCK_THRESHOLD` | `10` | Threshold for low‑stock alerts |
| `ADMIN_BOOTSTRAP_ENABLED` | `true` | Create bootstrap admin on startup if missing |
| `ADMIN_EMAIL` | `admin@example.com` | Bootstrap admin email |
| `ADMIN_PASSWORD` | `password123` | Bootstrap admin password |
| `ADMIN_NAME` | `Admin` | Bootstrap admin display name |

---

## Project structure

```
src/main/java/com/easy/order
├── audit/          # Audit change-set helpers
├── config/         # Security, async, OpenAPI, admin bootstrap
├── controller/     # REST endpoints (including SSE)
├── dto/            # Request/response records
├── entity/         # JPA entities & enums
├── event/          # Domain events + after-commit publisher
├── exception/      # Custom exceptions & global handler
├── mapper/         # Entity <-> DTO mapping
├── realtime/       # SSE registry, publisher, listeners, subscriptions
├── repository/     # Spring Data JPA repositories
├── security/       # JWT filter, JwtService, UserDetailsService
└── service/        # Business logic (interfaces + impl)

src/main/resources
├── application.yml          # Base config
├── application-dev.yml      # Dev profile
├── application-prod.yml     # Prod profile
└── db/migration/            # Flyway migrations (schema)

scripts/demo.sh              # End-to-end curl happy path
docker-compose.yml           # MySQL + API one-command demo
Dockerfile
```

---

## Troubleshooting

- **App won't start / `ddl-auto: validate` error** — the schema didn't migrate. Make sure MySQL is reachable and let Flyway run on startup; check the logs for the failing migration.
- **`401 Unauthorized`** — missing/expired token. Re‑login and resend `Authorization: Bearer <token>`.
- **`403 Forbidden`** — you're authenticated but lack the role (e.g. a customer hitting an admin endpoint). Remember: public registration cannot create admins.
- **`409 Conflict` on order** — insufficient stock, or an optimistic‑lock clash under concurrency; retry.
- **SSE "nothing happens" in a tool** — confirm the URL has the `/api` prefix, include the `Authorization` header, and use a client that streams (e.g. `curl -N`).
- **Docker MySQL not ready** — Compose waits for the MySQL healthcheck; if the app still fails, check `docker compose logs mysql`.

## License

This project is licensed under the [MIT License](LICENSE).
