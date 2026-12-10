# PizzaFlow

PizzaFlow is a web system for a small pizzeria built for the *Projektowanie Systemów Informatycznych* (PSI) course. Requirements and architecture documents are in [docs/](docs/).

## Architecture

- `frontend/` (`:4200`): Angular 22 + Tailwind CSS SPA served as a production build. Provides customer views (menu, pizza configurator, cart with coupons, delivery zone validation, checkout, live SSE order tracking, order history) and role-protected staff panels (`COOK`, `DISPATCHER`, `COURIER`).
- `backend/client-service/` (`:8081`, schema `client_schema`): Java 25 / Spring Boot 3 service handling user accounts (BCrypt + HS256 JWT), cached menu catalog (`@Cacheable("menu")`), pizza configuration, cart & coupon validation, Nominatim/OpenRouteService delivery zone estimation (2 s timeout + fallback), saved addresses, and order submission/history delegated to `kitchen-service`.
- `backend/kitchen-service/` (`:8082`, schema `kitchen_schema`): Java 25 / Spring Boot 3 service handling order intake, FIFO kitchen queue, oven batch scheduling, dine-in pizza counter, validated order status transitions, live Server-Sent Events (`SseEmitter`), cook/dispatcher/courier workflows, ingredient availability sync to `client-service`, and OpenRouteService route estimation with fallback.
- `postgres-db` (`:5432`): PostgreSQL 18 Alpine with two isolated schemas (`client_schema` and `kitchen_schema`) initialized by [database/init/01-create-schemas.sql](database/init/01-create-schemas.sql) and persisted in the `postgres_data` volume.

## Domain Rules & Decisions

- **Delivery zones** (road distance):
  - Zone 1 `(0, 3]` km: 6 PLN fee, 35 PLN minimum order
  - Zone 2 `(3, 6]` km: 12 PLN fee, 50 PLN minimum order
  - Zone 3 `(6, 10]` km: 18 PLN fee, 75 PLN minimum order
  - Over 10 km: delivery unavailable
- **Pizza configuration**: sizes `SMALL` (-3 PLN), `MEDIUM` (0 PLN), `LARGE` (+6 PLN); doughs `THIN` (0 PLN), `CLASSIC` (0 PLN), `THICK` (+3 PLN); up to 4 unique available addons.
- **Coupons**: single active coupon per order (`STUDENT15`, `PIZZA10`; `OLD20` inactive). Coupon minimum is checked against the pre-discount subtotal; delivery minimum is checked against the post-discount subtotal.
- **Oven & queue formula** (`OvenLoadCalculator`):
  - `totalPizzas = activeOnlinePizzas + dineInPizzas + additionalPizzas`
  - If `totalPizzas == 0`: `waitingMinutes = 0`
  - If `totalPizzas > 0`: `waitingMinutes = ceil(totalPizzas / 4) * 8 + 2` (4-pizza oven capacity, 8-minute bake cycle, 2-minute packing)
  - `estimatedDeliveryMinutes = waitingMinutes + routeMinutes`
- **Order status state machine**:
  `NEW -> ACCEPTED -> PREPARING -> BAKING -> READY -> IN_DELIVERY -> DELIVERED`
  Cancellation (`CANCELLED`) is allowed only before `PREPARING` (`NEW` or `ACCEPTED`). Illegal transitions return `409 Conflict`.
- **Dispatch & couriers**: 1 to 3 `READY` orders from the exact same zone per delivery trip. Courier becomes unavailable (`available = false`) on dispatch and returns to `available = true` automatically when all orders in the trip are marked `DELIVERED`.
- **Map API fallback**: Nominatim / OpenRouteService calls use a 2-second timeout. On missing credentials, timeout, or error, `client-service` falls back to Zone 1 (configurable) and `kitchen-service` falls back to stored/default route minutes (12 min), explicitly flagging `fallbackUsed = true` in the response and UI.

## HTTP & SSE Contracts

Authentication uses HS256 JWT tokens (`iss=pizzaflow`, `sub=<userId>`, `role=<ROLE>`) signed with the shared `JWT_SECRET`.

### `client-service` (`:8081/api/client`)

- `POST /auth/register`, `POST /auth/login` — returns `AuthResponse(accessToken, tokenType, expiresAt, userId, role, fullName, email)`
- `GET /menu?category=PIZZA|DRINK|SAUCE&available=true|false` — cached `MenuResponse(items, addons)`
- `POST /menu/configurations` — `ConfigurePizzaRequest` -> `PizzaConfigurationResponse`
- `PATCH /menu/{id}/availability`, `PATCH /menu/addons/{id}/availability`, `POST /menu/cache/refresh` — `COOK` / `DISPATCHER`
- `POST /cart/validate` — `CartValidationRequest` -> `CartSummary`
- `POST /delivery/estimate` — `DeliveryEstimateRequest` -> `DeliveryEstimateResponse`
- `GET /addresses`, `POST /addresses` — `CUSTOMER`
- `POST /orders` — guest or `CUSTOMER`, returns HTTP 201 `PlaceOrderResponse(..., trackingToken)`
- `GET /orders` — `CUSTOMER` order history delegated to `kitchen-service`

### `kitchen-service` (`:8082/api/kitchen`)

- `GET /queue/estimate?pizzaCount={count}` — `KitchenQueueEstimate(waitingMinutes)`
- `POST /orders` — `CUSTOMER` or `CLIENT_SERVICE`, returns HTTP 201 `KitchenOrderResponse(orderId, orderNumber, status, estimatedDeliveryMinutes, trackingToken)`
- `GET /orders?customerId={id}` — `CUSTOMER` (own `sub` only), `CLIENT_SERVICE`, or staff
- `GET /orders/{orderNumber}`, `POST /orders/{orderNumber}/cancel` — owner, staff, or `?trackingToken=`
- `GET /orders/{orderNumber}/events` — **SSE (`text/event-stream`)** authorized by `Authorization: Bearer <jwt>` or `?trackingToken=<token>`. Emits `order-status` JSON `{orderNumber, status, timestamp, estimatedDeliveryMinutes, waitingMinutes}` and `heartbeat` every 15 s.
- `GET /cook/queue`, `PATCH /cook/queue/dine-in`, `PATCH /cook/orders/{orderId}/status`, `GET /ingredients`, `PATCH /ingredients/{id}/availability` — `COOK` / `DISPATCHER`
- `GET /dispatch/ready-orders`, `GET /dispatch/couriers`, `POST /dispatch/deliveries` — `DISPATCHER`
- `GET /courier/deliveries`, `PATCH /courier/deliveries/{deliveryId}/orders/{orderId}/deliver` — `COURIER`

## Local Demo Accounts (`SEED_DATA_ENABLED=true`)

| Login | Role | Password |
|---|---|---|
| `customer` | `CUSTOMER` | `PizzaFlow!Customer2026` |
| `cook` | `COOK` | `PizzaFlow!Cook2026` |
| `dispatcher` | `DISPATCHER` | `PizzaFlow!Dispatcher2026` |
| `courier` | `COURIER` | `PizzaFlow!Courier2026` |

## Environment Variables

Copy `.env.example` to `.env` for local development (never commit `.env`):

- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`
- `JWT_SECRET` (minimum 32 UTF-8 bytes, identical across both backends)
- `ORS_API_KEY`, `PIZZERIA_LATITUDE`, `PIZZERIA_LONGITUDE` (optional; leaving blank activates explicit fallback mode)
- `FRONTEND_ORIGIN` (default `http://localhost:4200`)
- `SEED_DATA_ENABLED` (`true` for local Compose demo data, `false` in production)

## Run & Verify with Docker Compose

```powershell
docker compose config --quiet
docker compose build
docker compose up --build -d
docker compose ps
```

Endpoints:
- Frontend: `http://localhost:4200`
- Client Service health: `http://localhost:8081/actuator/health`
- Kitchen Service health: `http://localhost:8082/actuator/health`

## Tests

- `client-service` (`15` tests): authentication, BCrypt, role checks, menu caching, pizza configuration, coupons, delivery zones/fallback, CORS, `kitchen-service` client contract, and non-functional requirement **WNF-01** (`NonFunctionalPerformanceTests` verifying `< 200 ms` average response for cached menu and cart validation over 30 measured requests after 5 warmup requests).
- `kitchen-service` (`13` tests): security/JWT issuer validation, CORS, `OvenLoadCalculator` boundary cases (`0/1/4/5/8/9` pizzas + dine-in), SSE lifecycle/cleanup, order intake, status state machine, cancellation rules, dispatch zone/courier locking, ORS fallback, and courier completion.
- Frontend production build: `npm run build` in `frontend/`.
