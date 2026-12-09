# PizzaFlow

PizzaFlow is a web system for a small pizzeria. The Etap I requirements and Etap II architecture documents are in [docs/](docs/).

## Requirements and domain rules

- Customers browse available menu items, configure pizzas (up to four extras), use one active discount code, validate a delivery address, choose a payment method, place an order, and track its status. Order history is optional; the documents do not specify online payment processing.
- Kitchen staff process a FIFO order queue, mark ingredients unavailable, and account for dine-in pizzas; dispatchers assign available couriers; couriers update delivery status from a phone browser. Menu and ingredient availability must be reflected in the customer view.
- Delivery is limited to 10 km by road. Zone 1 (up to 3 km) costs 6 PLN with a 35 PLN minimum; zone 2 (over 3 to 6 km) costs 12 PLN with a 50 PLN minimum; zone 3 (over 6 to 10 km) costs 18 PLN with a 75 PLN minimum.
- The oven holds four pizzas per eight-minute cycle. A delivery estimate combines kitchen wait time and route time.
- Orders progress through `NOWE -> PRZYJETE -> W_PRZYGOTOWANIU -> W_PIECU -> GOTOWE -> W_DRODZE -> DOSTARCZONE`; cancellation is allowed only before preparation starts. Couriers can be assigned only when available.
- Non-functional requirements include a menu/cart API average response below 200 ms, BCrypt password hashes, JWT and role-protected staff views, and responsive browser layouts.

The course grades requirements/business models (F1), architecture (F2), and implementation/tests (F3) with weights 30%, 30%, and 40%; failing to submit an entire stage means failing the project.

## Architecture

- `frontend/`: Angular 22 SPA with Tailwind CSS, served as a production build on port 4200.
- `backend/client-service/`: Java 25 / Spring Boot 3 service on port 8081 for customer, menu, cart, discount, account, and address concerns; its Hibernate default schema is `client_schema`.
- `backend/kitchen-service/`: Java 25 / Spring Boot 3 service on port 8082 for kitchen queue, oven load, dispatch, delivery, and live status concerns; its Hibernate default schema is `kitchen_schema`.
- `postgres-db`: PostgreSQL 18 with one database and two schemas on port 5432, persisted in the `postgres_data` volume.
- Service-to-service order exchange uses REST; status updates use SSE; route/geocoding integration is planned against OpenStreetMap/OpenRouteService. Each backend currently exposes only the Actuator health endpoint while domain APIs are implemented in later work.

The course asks for at least three architecture views, at least two integration mechanisms, a runnable implementation, and a test of at least one non-functional requirement. The architecture document describes functional, deployment, and information views; REST, SSE, and the external map API provide integration paths.

## Document discrepancies to resolve

- The course guidance specifies teams of 3–4, while Etap I names two contributors and Etap II describes a two-person implementation team.
- Etap II still contains `<Project Name>` / `<Company Name>` template placeholders and describes PostgreSQL 16; this setup uses PostgreSQL 18 as requested.
- WF-05 omits `NOWE` and `GOTOWE`, which are present in RB-06 and the architecture flow. Use the RB-06 sequence consistently.
- RB-04's wording about dividing pizzas by oven loads needs a precise formula: `ceil(activePizzas / 4) * 8 minutes`; decide whether the new order is included in `activePizzas`.
- WF-09 allows `1..N` deliveries per route, RB-08 gives an example limit of 2–3, and Etap II uses 1–3. The implementation should confirm a fixed/configurable cap (the Etap II diagram suggests three) and keep deliveries in one zone.
- RB-01 overlaps at exactly 3 km and 6 km. The zones above use `(0, 3]`, `(3, 6]`, and `(6, 10]` km.
- Etap II proposes falling back to Zone 1 when the map API fails. That can misprice a delivery or accept an address beyond the 10 km limit; fail safely or require a verified/manual estimate rather than silently accepting a default zone.
- The documents use “OpenStreetMap” and “OpenRouteService” loosely for geocoding and route time. Confirm the exact providers/endpoints and required API key before implementing the integration.

## Run with Docker Compose

Docker Compose builds the two Java services and the production frontend, starts the database, and waits for its health check before starting the backends:

```powershell
docker compose config
docker compose up --build
```

Open `http://localhost:4200`; backend health endpoints are at `http://localhost:8081/actuator/health` and `http://localhost:8082/actuator/health`. On first startup, PostgreSQL creates both schemas from `database/init/01-create-schemas.sql`. Initialization scripts run only when the database volume is first created.

`.env.example` documents local environment variables. Compose defaults are for local development only; set real database credentials and a strong shared `JWT_SECRET` before deploying. Do not commit `.env`.

## Build and test locally

```powershell
Set-Location backend
mvn clean verify

Set-Location ..\frontend
npm ci
npm run build
```

The backend tests use H2 and exercise each service's health endpoint. The frontend build emits static production assets; the Docker image serves those assets on port 4200.