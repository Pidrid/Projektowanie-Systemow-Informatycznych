# PizzaFlow — handoff wdrożeniowy

Dokument stanu repozytorium i instrukcja kontynuacji projektu. Stan opisany poniżej odpowiada branchowi `main` po scaleniu implementacji `client-service` (:8081) oraz `kitchen-service` (:8082).

## 1. Stan obecny i kontrakty

### Repozytorium i wykonane prace

- Repozytorium: `Pidrid/Projektowanie-Systemow-Informatycznych`.
- Branch główny: `main` (po scaleniu `feat/client-service` oraz `feat/kitchen-service` do commita `619ec9d`).
- Repozytorium zawiera `backend/`, `frontend/`, `database/`, `docs/`, `docker-compose.yml`, `.env.example` i `README.md`. Lokalny `.env` jest ignorowany przez Git; nie kopiować jego zawartości do dokumentacji ani do commitów.
- Docker Compose definiuje `postgres-db` (`postgres:18-alpine`), `client-service` (:8081), `kitchen-service` (:8082) oraz `frontend-app` (:4200) we wspólnej sieci `pizzaflow-net`. Dane bazy trzyma named volume `postgres_data`; skrypt `database/init/01-create-schemas.sql` tworzy schematy `client_schema` i `kitchen_schema` przy pierwszej inicjalizacji wolumenu.
- `client-service` (:8081, `client_schema`) realizuje konta, logowanie/rejestrację (BCrypt + JWT HS256), katalog menu z cache (`@Cacheable("menu")`), konfigurator pizzy, walidację koszyka i kuponów, adresy, estymację dostawy (Nominatim + OpenRouteService z timeoutem 2 s i fallbackiem) oraz składanie i historię zamówień delegowaną do `kitchen-service`.
- `kitchen-service` (:8082, `kitchen_schema`) jest w pełni zaimplementowany:
  - encje i repozytoria (`orders`, `order_items`, `delivery_zones`, `kitchen_queue`, `kitchen_tasks`, `deliveries`, `couriers`, `ingredient_availability`) oraz `KitchenDataSeeder` (`app.seed.enabled=true` w Compose);
  - Spring Security Resource Server JWT HS256 (`iss=pizzaflow`, wspólny `JWT_SECRET`, role `CUSTOMER`, `COOK`, `DISPATCHER`, `COURIER`, token serwisowy `CLIENT_SERVICE`, kontrola własności po `sub`, CORS pod `FRONTEND_ORIGIN`);
  - kolejka FIFO, ręczna korekta pizz stacjonarnych, piec (4 pizze / cykl 8 min + 2 min pakowania), walidowana maszyna stanów (`NEW -> ACCEPTED -> PREPARING -> BAKING -> READY -> IN_DELIVERY -> DELIVERED`, `CANCELLED` tylko przed `PREPARING`) z blokadami przeciw wyścigom;
  - strumień SSE (`SseEmitter`) na żywo z heartbeatem i czyszczeniem zamkniętych emitterów;
  - panele kucharza (kolejka, statusy, licznik lokalu, blokowanie składników z synchronizacją cache w `client-service`), dyspozytora (przypisywanie wolnego kuriera do 1–3 gotowych zamówień z jednej strefy + OpenRouteService z timeoutem 2 s i fallbackiem) oraz kuriera (lista kursów, potwierdzenie `DELIVERED` i automatyczne zwolnienie kuriera po zakończeniu kursu);
  - testy jednostkowe, bezpieczeństwa, kontraktowe i przepływu (`13` testów w `kitchen-service`, `14` testów w `client-service`).
- Frontend (`frontend/`): aktualnie wyłącznie szkielet Angular 22 + Tailwind CSS (ekran startowy); widoki klienta i paneli pracowników wymagają pełnej implementacji.

### Kontrakt HTTP `client-service` (:8081)

Wszystkie endpointy są pod `/api/client`. JWT jest bearer tokenem podpisanym HS256 (`iss=pizzaflow`, `sub` jako tekstowe ID użytkownika, `userId`, `role`, `email`, `iat`, `exp`, domyślnie 12 h). Role: `CUSTOMER`, `COOK`, `DISPATCHER`, `COURIER` (mapowane na `ROLE_<role>`).

| Endpoint | Dostęp i kontrakt |
|---|---|
| `POST /api/client/auth/register` | Publiczny. Body: `RegistrationRequest(fullName, email, phone, login, password)`. Zwraca `AuthResponse(accessToken, tokenType, expiresAt, userId, role, fullName, email)`. |
| `POST /api/client/auth/login` | Publiczny. Body: `LoginRequest(login, password)`. Zwraca `AuthResponse`. |
| `GET /api/client/menu?category=PIZZA&available=true` | Publiczny. Kategorie: `PIZZA`, `DRINK`, `SAUCE`; `available` domyślnie `true`. Zwraca `MenuResponse(items, addons)` z cache. |
| `POST /api/client/menu/configurations` | Publiczny. Body: `ConfigurePizzaRequest(menuItemId, size, dough, addonIds)` (`SMALL`/`MEDIUM`/`LARGE`, `THIN`/`CLASSIC`/`THICK`, max 4 dodatki). Zwraca `PizzaConfigurationResponse`. |
| `PATCH /api/client/menu/{id}/availability` | `COOK` lub `DISPATCHER`. Body: `AvailabilityRequest(available)`. |
| `PATCH /api/client/menu/addons/{id}/availability` | `COOK` lub `DISPATCHER`. Body: `AvailabilityRequest(available)`. |
| `POST /api/client/menu/cache/refresh` | `COOK` lub `DISPATCHER`. Unieważnia cache menu. |
| `POST /api/client/cart/validate` | Publiczny. Body: `CartValidationRequest(items, couponCode, deliveryZoneCode)`. Zwraca `CartSummary`. |
| `POST /api/client/delivery/estimate` | Publiczny. Body: `{street, houseNumber, apartmentNumber, postalCode, city}`. Zwraca `DeliveryEstimateResponse` (`zoneCode`, `distanceKm`, `routeMinutes`, `latitude`, `longitude`, `deliveryFee`, `minimumOrderAmount`, `fallbackUsed`, `message`). |
| `GET /api/client/addresses` | `CUSTOMER`. Lista adresów zalogowanego użytkownika. |
| `POST /api/client/addresses` | `CUSTOMER`. Zapisuje adres i zwraca `AddressResponse`. |
| `POST /api/client/orders` | Publiczny (gość) lub `CUSTOMER`. Body: `PlaceOrderRequest`. Zwraca HTTP 201 `PlaceOrderResponse(orderNumber, orderId, status, estimatedDeliveryMinutes, total, deliveryZoneCode, fallbackEstimate, message)`. |
| `GET /api/client/orders` | `CUSTOMER`. Zwraca `List<OrderHistoryItem>` delegowaną do `kitchen-service`. |

### Kontrakt HTTP i SSE `kitchen-service` (:8082)

Wszystkie endpointy pod `/api/kitchen` wymagają poprawnego JWT HS256 (`iss=pizzaflow`), z wyjątkiem `/api/kitchen/orders/{orderNumber}/events`, który dopuszcza również `?trackingToken=<token>`.

| Endpoint | Dostęp i kontrakt |
|---|---|
| `GET /api/kitchen/queue/estimate?pizzaCount={count}` | Dowolna rola (`CUSTOMER`, `CLIENT_SERVICE`, pracownicy). Zwraca `KitchenQueueEstimate(waitingMinutes)`. |
| `POST /api/kitchen/orders` | `CUSTOMER` (zgodność `customerId == sub`) lub `CLIENT_SERVICE`. Przyjmuje `KitchenOrderRequest`, zwraca HTTP 201 `KitchenOrderResponse(orderId, orderNumber, status, estimatedDeliveryMinutes)`. |
| `GET /api/kitchen/orders?customerId={id}` | `CUSTOMER` (wyłącznie własne `sub`), `CLIENT_SERVICE` lub pracownik. Zwraca `List<OrderHistoryItem(orderId, orderNumber, status, placedAt, total, estimatedDeliveryMinutes)>`. |
| `GET /api/kitchen/orders/{orderNumber}` | Właściciel (`sub == customerId`), pracownik lub `?trackingToken=`. Zwraca `OrderStatusResponse(orderId, orderNumber, status, estimatedDeliveryMinutes, updatedAt)`. |
| `POST /api/kitchen/orders/{orderNumber}/cancel` | Właściciel (`CUSTOMER`), `COOK`, `DISPATCHER` lub `?trackingToken=`. Dozwolone tylko przed `PREPARING` (w przeciwnym razie `409 Conflict`). |
| `GET /api/kitchen/orders/{orderNumber}/events` | **SSE (`text/event-stream`)**. Autoryzacja: nagłówek `Authorization: Bearer <jwt>` (właściciel `CUSTOMER` albo `COOK`/`DISPATCHER`/`COURIER`) lub parametr `?trackingToken=<token>`. Zdarzenia: `event: order-status` z JSON `{"orderNumber":"PZ-201","status":"BAKING","timestamp":"...","estimatedDeliveryMinutes":20,"waitingMinutes":10}` oraz `event: heartbeat` (`ping` co 15 s). Przy statusie `DELIVERED`/`CANCELLED` serwer wysyła zdarzenie i zamyka strumień. |
| `GET /api/kitchen/cook/queue` | `COOK` lub `DISPATCHER`. Zwraca `KitchenQueueSnapshot(ovenCapacity, bakeCycleMinutes, packingMinutes, dineInPizzaCount, activeOnlinePizzaCount, estimatedNextOrderWaitingMinutes, tasks)`. |
| `PATCH /api/kitchen/cook/queue/dine-in` | `COOK` lub `DISPATCHER`. Body: `{"dineInPizzaCount": <int >= 0>}`. Zwraca zaktualizowany `KitchenQueueSnapshot`. |
| `PATCH /api/kitchen/cook/orders/{orderId}/status` | `COOK` lub `DISPATCHER`. Body: `{"status": "ACCEPTED"\|"PREPARING"\|"BAKING"\|"READY"}`. Zwraca `OrderStatusResponse` (nielegalne przejście -> `409 Conflict`). |
| `GET /api/kitchen/ingredients` | `COOK` lub `DISPATCHER`. Lista składników/dodatków z `kitchen_schema`. |
| `PATCH /api/kitchen/ingredients/{id}/availability` | `COOK` lub `DISPATCHER`. Body: `{"available": true\|false}`. Aktualizuje dostępność i wywołuje synchronizację cache menu w `client-service`. |
| `GET /api/kitchen/dispatch/ready-orders` | `DISPATCHER`. Lista zamówień w statusie `READY` (FIFO). |
| `GET /api/kitchen/dispatch/couriers` | `DISPATCHER`. Lista wszystkich kurierów i ich dostępności. |
| `POST /api/kitchen/dispatch/deliveries` | `DISPATCHER`. Body: `{"courierId": <id>, "orderIds": [<id1>, ...]}` (1–3 zamówienia `READY` z tej samej strefy). Zwraca HTTP 201 `DeliveryResponse(deliveryId, courierId, courierName, deliveryZoneCode, estimatedRouteMinutes, fallbackUsed, status, dispatchedAt, completedAt, orders)`. |
| `GET /api/kitchen/courier/deliveries` | `COURIER`. Lista aktywnych (`IN_PROGRESS`) kursów przypisanych do zalogowanego kuriera (`sub` -> `couriers.user_id`). |
| `PATCH /api/kitchen/courier/deliveries/{deliveryId}/orders/{orderId}/deliver` | `COURIER`. Oznacza zamówienie jako `DELIVERED`; po dostarczeniu ostatniego zamówienia w kursie ustawia `Delivery.status = COMPLETED` i `Courier.available = true`. |

### Reguły domenowe zaimplementowane w backendzie

- Strefy dowozu: Strefa 1 `(0, 3]` km — 6 PLN, min. 35 PLN; Strefa 2 `(3, 6]` km — 12 PLN, min. 50 PLN; Strefa 3 `(6, 10]` km — 18 PLN, min. 75 PLN; powyżej 10 km brak dowozu.
- Wzór kolejki i pieca (`OvenLoadCalculator`):
  - `totalPizzas = activeOnlinePizzas + dineInPizzas + additionalPizzas`
  - dla `totalPizzas == 0`: `waitingMinutes = 0`
  - dla `totalPizzas > 0`: `waitingMinutes = ceil(totalPizzas / 4) * 8 + 2` (cykl 8 min dla max 4 pizz + 2 min pakowania)
  - `estimatedDeliveryMinutes = waitingMinutes + routeMinutes`
- Maszyna stanów: `NEW -> ACCEPTED -> PREPARING -> BAKING -> READY -> IN_DELIVERY -> DELIVERED`; `CANCELLED` wyłącznie ze stanów `NEW` i `ACCEPTED`.

### Lokalne konta demonstracyjne (`SEED_DATA_ENABLED=true`)

| Login | Rola | Hasło |
|---|---|---|
| `customer` | `CUSTOMER` | `PizzaFlow!Customer2026` |
| `cook` | `COOK` | `PizzaFlow!Cook2026` |
| `dispatcher` | `DISPATCHER` | `PizzaFlow!Dispatcher2026` |
| `courier` | `COURIER` | `PizzaFlow!Courier2026` |

## 2. Pozostałe zadania do wykonania

### A. Kompletny frontend Angular + Tailwind CSS (:4200)

- Zachowaj Angular standalone, routing i Tailwind z istniejącego szkieletu `frontend/`. Wydziel typowane modele/DTO, guardy ról, interceptor JWT oraz serwisy HTTP dla `client-service` (`:8081`) i `kitchen-service` (`:8082`) z konfigurowalnymi URL-ami API.
- **Widoki klienta**:
  1. katalog menu z kategoriami (`PIZZA`, `DRINK`, `SAUCE`) i stanem dostępności;
  2. modal konfiguratora pizzy (rozmiar, ciasto, maksymalnie 4 dodatki, dynamiczna cena);
  3. koszyk z kodem rabatowym, sumą, opłatą za dowóz i walidacją minimum;
  4. formularz adresu, kontrola strefy, jawny komunikat fallbacku mapy i złożenie zamówienia (z wyborem płatności i uwagami);
  5. śledzenie `/status/:orderNumber` na żywo przez SSE (`GET /api/kitchen/orders/{orderNumber}/events`) — pamiętaj, że natywny `EventSource` w przeglądarce nie wysyła nagłówka `Authorization`, więc użyj np. `fetch` streaming (`@microsoft/fetch-event-source` lub własny czytnik `ReadableStream` z `Authorization: Bearer`) dla zalogowanego klienta albo uzgodnionego mechanizmu śledzenia, z obsługą reconnect, błędów i statusów końcowych;
  6. historia zamówień zalogowanego klienta (`GET /api/client/orders`) oraz obsługa zapisanych adresów (`GET/POST /api/client/addresses`).
- **Widoki pracowników**: logowanie oraz dedykowane panele chronione rolami dla:
  - `COOK`: kolejka FIFO (`GET /api/kitchen/cook/queue`), zmiana statusów (`PATCH /api/kitchen/cook/orders/{orderId}/status`), licznik pizz stacjonarnych (`PATCH /api/kitchen/cook/queue/dine-in`) i blokowanie składników (`GET/PATCH /api/kitchen/ingredients/{id}/availability`);
  - `DISPATCHER`: gotowe zamówienia i lista kurierów (`GET /api/kitchen/dispatch/ready-orders`, `/couriers`), grupowanie 1–3 zamówień z jednej strefy i przypisanie kuriera (`POST /api/kitchen/dispatch/deliveries`) z prezentacją czasu przejazdu i fallbacku ORS;
  - `COURIER`: mobilny widok aktywnego kursu (`GET /api/kitchen/courier/deliveries`) i potwierdzanie dostarczenia (`PATCH /api/kitchen/courier/deliveries/{deliveryId}/orders/{orderId}/deliver`).
- Zapewnij pełne RWD (bez poziomego przewijania na telefonie i desktopie), stany ładowania/błędów oraz dostępność formularzy.

### B. Brakujące testy (wydajnościowe i end-to-end)

- Testy frontendowe (Angular unit/component tests) dla konfiguratora, koszyka, paneli i serwisów.
- Automatyczny test wymagania niefunkcjonalnego `WNF-01` (`< 200 ms` średni czas odpowiedzi dla menu/koszyka z cache w kontrolowanych warunkach — w `client-service` istnieje już test w `ClientServiceApplicationTests`; zweryfikuj i opisz metodę pomiaru lub dodaj test HTTP na uruchomionym stosie).
- Testy integracyjne / end-to-end (np. Playwright/Cypress lub skrypt weryfikacyjny API + UI) sprawdzające pełny przepływ: rejestracja/logowanie -> konfiguracja pizzy -> koszyk/kupon -> estymacja strefy -> złożenie zamówienia -> kolejka kucharza -> SSE status -> przydział dyspozytora -> dostarczenie przez kuriera.

### C. Aktualizacja `README.md` i końcowa weryfikacja stosu

- Zaktualizuj `README.md` o pełną listę endpointów `client-service` i `kitchen-service`, DTO, konta lokalne, zmienne `.env`, architekturę, obsługę fallbacków oraz wyniki testów (w tym `WNF-01 < 200 ms`).
- Przed oddaniem uruchom i zweryfikuj pełny stos:
  - `docker compose config --quiet`
  - `docker compose build --no-cache`
  - `docker compose up --build -d`
  - `docker compose ps`, healthchecki `:8081/actuator/health` i `:8082/actuator/health`, połączenie z PostgreSQL (`postgres_data` bez usuwania wolumenu) oraz aplikację Angular na `http://localhost:4200`.

## Zasady pracy i prompt startowy dla kolejnego agenta

```text
Kontynuuj wdrożenie PizzaFlow w tym repozytorium. Najpierw dokładnie przeczytaj HANDOFF.md, README.md oraz dokumenty PDF w docs/ (Etap I, Etap II i wytyczne PSI), a następnie sprawdź aktualny git status, branch, log i strukturę plików.

Backend (client-service :8081 i kitchen-service :8082) jest już zaimplementowany i scalony na main. Twoim zadaniem jest dokończenie projektu:
1. Utwórz osobny branch roboczy od aktualnego main (np. feat/frontend-and-e2e).
2. Zaimplementuj kompletny frontend Angular + Tailwind CSS (:4200) dla klienta (menu, konfigurator pizzy, koszyk z kuponem, weryfikacja adresu/strefy, składanie zamówienia, śledzenie statusu na żywo przez SSE z kitchen-service, historia i adresy) oraz panele pracowników (COOK, DISPATCHER, COURIER) zgodnie z kontraktami z HANDOFF.md.
3. Napisz brakujące testy (testy frontendowe, test wymagania niefunkcjonalnego < 200 ms oraz testy end-to-end pełnego przepływu klient–kuchnia–dyspozytor–kurier).
4. Zaktualizuj README.md i zweryfikuj pełny stos w `docker compose up --build -d` (healthchecki, PostgreSQL, frontend :4200).

Zasady Git i jakości:
- Rób małe, częste, atomowe commity na bieżąco po KAŻDYM ukończonym podzadaniu (osobno np. modele/serwisy API, widoki klienta, śledzenie SSE, panel kucharza, panel dyspozytora/kuriera, testy E2E, README).
- Przed każdym commitem uruchom właściwe testy/build, sprawdź `git diff --cached --check` i upewnij się, że nie ma sekretów (.env) ani żadnych dopisków o autorstwie/współautorstwie AI ("Co-authored-by" itp.) w commitach, kodzie ani dokumentacji.
- Nie scalaj brancha do main bez wyraźnej zgody użytkownika, nie rób `git push` i nie usuwaj wolumenu `postgres_data`.
```
