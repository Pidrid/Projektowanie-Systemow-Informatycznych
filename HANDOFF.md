# PizzaFlow — handoff wdrożeniowy

Dokument stanu repozytorium i instrukcja kontynuacji projektu na innym komputerze. Stan opisany poniżej odpowiada branchowi `main` po scaleniu implementacji `client-service`; przyszły agent powinien najpierw sprawdzić bieżący stan Git i zaktualizować informacje, jeśli repozytorium zdążyło się zmienić.

## 1. Stan obecny i kontrakty

### Repozytorium i wykonane prace

- Repozytorium: `Pidrid/Projektowanie-Systemow-Informatycznych`.
- Branch główny: `main`. Stan bazowy przed dodaniem tego dokumentu: `dc622e2` (`Add client service runtime configuration`).
- Branch `feat/client-service` zawiera te same zmiany i został scalony do `main` fast-forwardem. Implementacyjne commity: `fe77554` (`Add client service APIs and domain flows`) i `dc622e2`.
- Commit `6181909` dodał dokumentację wymagań oraz konfigurację Docker/bazy, `223ca2a` szkielety usług Spring Boot, a `fa9d895` szkielet Angular.
- Repozytorium zawiera `backend/`, `frontend/`, `database/`, `docs/`, `docker-compose.yml`, `.env.example` i `README.md`. Lokalny `.env` jest ignorowany przez Git; nie kopiować jego zawartości do dokumentacji ani do commitów.
- Docker Compose definiuje `postgres-db` na `postgres:18-alpine`, `client-service`, `kitchen-service` oraz `frontend-app` we wspólnej sieci `pizzaflow-net`. Dane bazy trzyma named volume `postgres_data`; skrypt `database/init/01-create-schemas.sql` tworzy `client_schema` i `kitchen_schema` przy pierwszej inicjalizacji wolumenu.
- `client-service` działa na porcie 8081 i ma anglojęzyczne encje JPA dla użytkowników, kont, adresów, elementów menu, dodatków i kuponów. Zawiera seed danych, BCrypt, JWT, role, CORS, filtrowanie i cache menu, konfigurację pizzy, walidację koszyka i kuponów, estymację dostawy przez Nominatim/OpenRouteService z timeoutem 2 s i widocznym fallbackiem, a także obsługę adresów, składania zamówień i historii delegowanej do kuchni.
- JPA obu backendów wskazuje schemat przez `DB_SCHEMA`; obecna konfiguracja używa `ddl-auto: update`, a repo nie ma jeszcze Flyway/Liquibase. Przy dalszym rozwoju oceń dodanie wersjonowanych migracji zamiast polegania na automatycznej zmianie schematu.
- `kitchen-service` na porcie 8082 ma na tym etapie jedynie szkielet Spring Boot z testem health; jego domena, API, persystencja oraz bezpieczeństwo wymagają implementacji.
- Frontend to szkielet Angular 22 + Tailwind CSS, budowany produkcyjnie i serwowany na porcie 4200. Widoki klienta i paneli pracowników wymagają implementacji.
- Walidacja wykonana na `main` 2026-12-09: `docker compose build --no-cache client-service` przeszedł (`14` testów), build kuchni przeszedł (`1` test), a produkcyjny build Angulara z Node 26 przeszedł. Pełne `docker compose build` również zakończyło się powodzeniem. To bazowy wynik; powtórzyć po każdej zmianie.
- Cały kod i artefakty domenowe muszą używać angielskich nazw: klasy, pakiety, pliki, pola, metody, encje, DTO, endpointy, wartości enumów i tabele/kolumny. Dozwolone są polskie treści widoczne dla użytkownika, jeśli są potrzebne. Schematy PostgreSQL to `client_schema` i `kitchen_schema`; nie zmieniać ich na polskie nazwy.

### Kontrakt HTTP `client-service` (:8081)

Wszystkie endpointy są pod `/api/client`. JWT jest bearer tokenem podpisanym HS256, wystawianym przez `client-service`. Claims: `iss=pizzaflow`, `sub` jako tekstowy identyfikator użytkownika, `userId` jako identyfikator użytkownika, `role` jako angielska rola, `email`, `iat` i `exp`. Weryfikacja tokenów wymaga tego samego `JWT_SECRET` po obu stronach; klucz musi mieć co najmniej 32 bajty UTF-8. Token użytkownika domyślnie wygasa po 12 godzinach. Role aplikacji to `CUSTOMER`, `COOK`, `DISPATCHER` i `COURIER`; Spring mapuje claim `role` na authority z prefiksem `ROLE_`.

| Endpoint | Dostęp i kontrakt |
|---|---|
| `POST /api/client/auth/register` | Publiczny. Body: `RegistrationRequest(fullName, email, phone, login, password)`. Tworzy użytkownika z rolą `CUSTOMER`; hasło jest hashowane BCrypt. Odpowiedź `AuthResponse(accessToken, tokenType, expiresAt, userId, role, fullName, email)`. |
| `POST /api/client/auth/login` | Publiczny. Body: `LoginRequest(login, password)`; odpowiedź jak wyżej. |
| `GET /api/client/menu?category=PIZZA&available=true` | Publiczny. Kategorie: `PIZZA`, `DRINK`, `SAUCE`; `available` domyślnie `true`. `MenuResponse` zawiera `items` oraz `addons`. Odpowiedź jest cache’owana; zmiany dostępności dań/dodatków i ręczne odświeżenie cache unieważniają cache. |
| `POST /api/client/menu/configurations` | Publiczny. Body: `ConfigurePizzaRequest(menuItemId, size, dough, addonIds)`. Rozmiary: `SMALL`, `MEDIUM`, `LARGE`; ciasto: `THIN`, `CLASSIC`, `THICK`; maksymalnie 4 unikalne, dostępne dodatki. Odpowiedź `PizzaConfigurationResponse` zawiera konfigurację i `unitPrice`. |
| `PATCH /api/client/menu/{id}/availability` | Wymaga roli `COOK` lub `DISPATCHER`. Body: `AvailabilityRequest(available)`. |
| `PATCH /api/client/menu/addons/{id}/availability` | Wymaga roli `COOK` lub `DISPATCHER`. Body: `AvailabilityRequest(available)`. |
| `POST /api/client/menu/cache/refresh` | Wymaga roli `COOK` lub `DISPATCHER`; unieważnia cache. |
| `POST /api/client/cart/validate` | Publiczny. Body: `CartValidationRequest(items, couponCode, deliveryZoneCode)`. Każda pozycja ma `menuItemId`, `quantity`, opcjonalne `size`, `dough` i `addonIds`. `CartSummary` zwraca pozycje, `subtotal`, kod i `discount`, `deliveryFee`, `total`, `minimumOrderAmount`, `meetsMinimumOrder` oraz komunikat. Minimum kuponu liczone jest od kwoty przed rabatem, a minimum dostawy od kwoty po rabacie. |
| `POST /api/client/delivery/estimate` | Publiczny. Body adresu: `street`, `houseNumber`, opcjonalne `apartmentNumber`, `postalCode` w formacie `NN-NNN`, `city`. Odpowiedź zawiera `zoneCode`, dystans, czas trasy, współrzędne, opłatę, minimum strefy, `fallbackUsed` i komunikat. |
| `GET /api/client/addresses` | Wymaga roli `CUSTOMER`; zwraca adresy zalogowanego użytkownika. |
| `POST /api/client/addresses` | Wymaga roli `CUSTOMER`; body to adres jak powyżej, odpowiedź `AddressResponse`. |
| `POST /api/client/orders` | Publiczny dla gościa lub dostępny z JWT klienta. Body `PlaceOrderRequest(items, couponCode, deliveryAddress, paymentMethod, customerName, customerPhone, customerEmail, customerNotes)`. `paymentMethod`: `CASH` lub `CARD_ON_DELIVERY`. Użytkownik zalogowany musi mieć rolę `CUSTOMER`; gość podaje dane kontaktowe. Odpowiedź `PlaceOrderResponse(orderNumber, orderId, status, estimatedDeliveryMinutes, total, deliveryZoneCode, fallbackEstimate, message)`. Zwraca HTTP 201. |
| `GET /api/client/orders` | Wymaga roli `CUSTOMER`; zwraca historię zamówień zalogowanego klienta, przekazaną przez `client-service` do kuchni. |

### Kontrakt REST między usługami

`KitchenServiceClient` w `client-service` wysyła bearer JWT klienta, jeśli zamówienie/historia pochodzi od zalogowanego użytkownika. Dla gościa używa krótkotrwałego (2 min), podpisanego wspólnym `JWT_SECRET` tokenu usługi z `iss=pizzaflow`, `sub=client-service`, `role=CLIENT_SERVICE` i `service=client-service`. Kuchnia powinna akceptować ten token wyłącznie do operacji service-to-service, a zwykłe tokeny autoryzować według roli i właściciela zasobu. Nie ufać samemu `customerId` z body lub query; weryfikować jego zgodność z JWT.

| Wywołanie z `client-service` | Kontrakt oczekiwany od `kitchen-service` |
|---|---|
| `GET /api/kitchen/queue/estimate?pizzaCount={count}` | Zwraca JSON `KitchenQueueEstimate(waitingMinutes: integer >= 0)`. |
| `POST /api/kitchen/orders` | Przyjmuje `KitchenOrderRequest`: `customerId`, `customerName`, `customerEmail`, `customerPhone`, `deliveryAddress`, `deliveryZoneCode`, `distanceKm`, `routeMinutes`, `estimatedDeliveryMinutes`, `paymentMethod`, `paymentStatus`, `subtotal`, `discount`, `deliveryFee`, `total`, `couponCode`, `customerNotes`, `items`. `deliveryAddress`: `street`, `houseNumber`, `apartmentNumber`, `postalCode`, `city`, `latitude`, `longitude`. Element `items`: `menuItemId`, `name`, `category`, `quantity`, `size`, `dough`, lista nazw `addons`, `unitPrice`, `lineTotal`. Zwraca `KitchenOrderResponse(orderId, orderNumber, status, estimatedDeliveryMinutes)`; klient formatuje numer z prefiksem `#`, jeśli kuchnia go nie dodała. |
| `GET /api/kitchen/orders?customerId={id}` | Zwraca tablicę `OrderHistoryItem(orderId, orderNumber, status, placedAt, total, estimatedDeliveryMinutes)`. Autoryzacja kuchni musi wymuszać, że klient może odczytać wyłącznie własne zamówienia; token usługi ma uprawnienia tylko do bezpiecznego pośredniczenia w odczycie. |

Klient używa `KITCHEN_SERVICE_URL` (Compose: `http://kitchen-service:8082`), timeout połączenia 2 s i odczytu 4 s. Błędy połączenia zwracane są klientowi jako `503 Service Unavailable`. Kontrakt nie jest jeszcze wdrożony w kuchni; do czasu jego implementacji przepływ złożenia zamówienia/historyczny nie działa end-to-end.

### Reguły domenowe z dokumentów

W dokumentach źródłowych Etapu I, Etapu II oraz wytycznych PSI opisano m.in. katalog i konfigurację pizzy z maksymalnie 4 dodatkami, kody rabatowe, strefy dowozu, kolejkę FIFO, piec, statusy zamówienia, dyspozytora i kurierów. Aktualne założenia implementacyjne i rozbieżności:

- Dowóz drogowy: strefa 1 do 3 km — 6 PLN, minimum 35 PLN; strefa 2 powyżej 3 do 6 km — 12 PLN, minimum 50 PLN; strefa 3 powyżej 6 do 10 km — 18 PLN, minimum 75 PLN; powyżej 10 km bez dowozu. Granice przyjęte w kodzie to `(0,3]`, `(3,6]`, `(6,10]` km, ponieważ dokument ma niejednoznaczność dokładnie przy 3 i 6 km.
- Piec obsługuje maksymalnie 4 pizze na cykl wypieku trwający 8 min. Dokumenty nie rozstrzygają w pełni sposobu liczenia kolejek, uwzględnienia zamówienia stacjonarnego ani czasu pakowania. Przed implementacją ustalić i przetestować jawny wzór, np. `ceil(activePizzas / 4) * 8 min + packingTime`; wyjaśnić, czy `activePizzas` zawiera właśnie złożone zamówienie.
- Przepływ statusów z Etapu II/RB-06: `NEW -> ACCEPTED -> PREPARING -> BAKING -> READY -> IN_DELIVERY -> DELIVERED`; anulowanie (`CANCELLED`) jest dozwolone wyłącznie przed rozpoczęciem przygotowania. Etap I/WF-05 pomija część stanów, dlatego używać spójnego i walidowanego grafu statusów.
- Dokumenty różnią się co do liczby dostaw w jednym kursie: zakres `1..N`, przykład 2–3 oraz schemat 1–3. Przyjąć limit 1–3, zgodny z poleceniem wdrożeniowym i Etapem II, albo udokumentować świadomą zmianę. W jednej trasie grupować tylko zamówienia z tej samej strefy.
- Wymaganie niefunkcjonalne menu/koszyka: średnia odpowiedzi poniżej 200 ms; hasła BCrypt; widoki pracowników chronione JWT i rolami; responsywny interfejs.
- Wytyczne kursu oceniają wymagania/model biznesowy, architekturę i implementację/testy wagami odpowiednio 30%, 30%, 40%; brak całego etapu może skutkować niezaliczeniem projektu. Wymagane są co najmniej trzy perspektywy architektury, co najmniej dwa mechanizmy integracji, działająca implementacja i test wymagania niefunkcjonalnego.
- W PDF-ach są niespójności: wytyczne sugerują zespół 3–4 osób, a Etapy I–II wymieniają po 2 osoby; Etap II ma pozostałości `<Project Name>` / `<Company Name>` i odniesienie do PostgreSQL 16, podczas gdy bieżący projekt używa PostgreSQL 18; WF-09, RB-08 i diagram Etapu II nie ustalają jednakowej maksymalnej wielkości kursu.
- Etap II sugeruje strefę 1 jako fallback przy awarii mapy. Bieżący klient używa konfigurowalnej strefy awaryjnej (domyślnie 1), oznacza wynik `fallbackUsed` i komunikuje konieczność ręcznego potwierdzenia. Rozstrzygnąć, czy produkcyjnie zamówienia w takim trybie wymagają akceptacji pracownika, czy mają być blokowane.
- Integracja lokalizacyjna: geokodowanie przez OpenStreetMap Nominatim, dystans drogowy i czas przez OpenRouteService. Wymagane są konfiguracja współrzędnych pizzerii i klucz ORS. Przy każdej awarii API odpowiedź powinna jawnie sygnalizować fallback; nie przedstawiać go jako zweryfikowanej trasy.

## 2. Przygotowanie drugiego komputera i kontenerów

### Narzędzia

- Git for Windows (lub Git) i dostęp do repozytorium GitHub.
- JDK 25. Projekt nie zawiera obecnie Maven Wrappera; zainstalować Maven 3.9+ albo dodać wrapper jako osobne, małe zadanie i potem preferować `mvnw`.
- Node.js 26 (albo zgodna wersja LTS) i npm zgodne z lockfile (aktualny `packageManager` to npm 11.21.3). Angular CLI 22; w repo można używać lokalnego CLI przez `npx ng`.
- Docker Desktop z Docker Compose (Windows/macOS) albo Docker Engine + Compose plugin (Linux).
- Visual Studio Code oraz rozszerzenia: Extension Pack for Java / Java Language Support, Spring Boot Extension Pack, Angular Language Service, Tailwind CSS IntelliSense, Docker oraz GitHub Copilot i GitHub Copilot Chat/Agents.

### Przygotowanie środowiska

1. Sklonuj repozytorium lub przejdź do istniejącego checkoutu. Przed rozpoczęciem prac sprawdź stan i branche:

   ```powershell
   git status --short
   git switch main
   git pull --ff-only
   git log --oneline -8
   ```

   Jeżeli `git status` nie jest czysty, nie nadpisuj zmian. Ustal ich właściciela i zachowaj je przed przełączaniem branchy.

2. Wyłącz automatyczne dopisywanie dodatkowego wpisu współautora do commitów w ustawieniach VS Code (User lub Workspace Settings):

   ```json
   {
     "git.addAICoAuthor": "off"
   }
   ```

   Po zmianie sprawdź treść roboczego commita przed zatwierdzeniem. Opcjonalnie skonfiguruj lokalny hook `commit-msg`, który odrzuci automatyczne linie współautora i inne niezamówione trailery. Hook pozostaje lokalny, chyba że zespół świadomie zdecyduje o jego wersjonowaniu.

3. Utwórz plik `.env` w katalogu głównym na podstawie `.env.example`, np.:

   ```powershell
   Copy-Item .env.example .env
   ```

   Ustaw lokalne wartości `POSTGRES_PASSWORD`, `JWT_SECRET` (losowe, co najmniej 32 bajty UTF-8, identyczne dla obu backendów), `ORS_API_KEY`, `PIZZERIA_LATITUDE`, `PIZZERIA_LONGITUDE` i, jeśli potrzeba, `FRONTEND_ORIGIN`. `.env` jest ignorowany przez Git — nigdy go nie dodawaj do stage, nie commituj i nie wklejaj jego sekretów do promptów, logów ani dokumentacji. W produkcji wyłącz `SEED_DATA_ENABLED` i zastąp wszystkie wartości lokalne sekretami zarządzanymi poza repozytorium.

4. Zweryfikuj konfigurację i uruchom całość:

   ```powershell
   docker compose config --quiet
   docker compose up --build -d
   docker compose ps
   ```

   Adresy lokalne: frontend `http://localhost:4200`, `client-service` `http://localhost:8081`, `kitchen-service` `http://localhost:8082`, PostgreSQL `localhost:5432`. Healthchecki backendów: `/actuator/health`.

5. Diagnostyka i zatrzymywanie:

   ```powershell
   docker compose ps -a
   docker compose logs -f postgres-db
   docker compose logs -f client-service
   docker compose logs -f kitchen-service
   docker compose logs -f frontend-app
   docker compose down
   ```

   `docker compose down` zatrzymuje i usuwa kontenery/sieć projektu, ale zachowuje named volume `postgres_data`. Nie używaj `docker compose down -v`, chyba że świadomie chcesz skasować lokalne dane. Wolumen sprawdź poleceniem `docker volume ls`; sieć: `docker network inspect pizzaflow-net`. Inicjalizacja SQL uruchamia się tylko przy pustym wolumenie. Jeśli init script zmienił się po pierwszym uruchomieniu, zastosuj zmianę ręcznie lub użyj nowego testowego wolumenu — nie kasuj danych bez zgody.

6. Backend w kontenerze buduje się i testuje poleceniem:

   ```powershell
   docker compose build --no-cache client-service
   docker compose build --no-cache kitchen-service
   ```

   Pełny build wszystkich obrazów:

   ```powershell
   docker compose build
   ```

   Lokalnie, jeśli JDK 25 i Maven są zainstalowane:

   ```powershell
   Set-Location backend
   mvn clean verify
   Set-Location ..\frontend
   npm ci
   npm run build
   ```

   Testy Angulara: `npm test` (jeśli w danym środowisku test runner jest skonfigurowany). Dockerfile frontendu zawsze uruchamia produkcyjny `npm run build`.

### Lokalne konta demonstracyjne

Seeder Compose tworzy następujące konta testowe (używaj wyłącznie lokalnie):

| Login | Rola | Hasło |
|---|---|---|
| `customer` | `CUSTOMER` | `PizzaFlow!Customer2026` |
| `cook` | `COOK` | `PizzaFlow!Cook2026` |
| `dispatcher` | `DISPATCHER` | `PizzaFlow!Dispatcher2026` |
| `courier` | `COURIER` | `PizzaFlow!Courier2026` |

Hasła są hashowane BCrypt. Konto i przykładowe dane nie są konfiguracją produkcyjną.

## 3. Zadanie implementacyjne — Etap 3 i Etap 4

Kontynuuj w `kitchen-service` oraz frontendzie, a potem wykonaj integrację end-to-end. Nie zakładaj, że sam build oznacza ukończenie funkcjonalności. Utrzymuj istniejący kontrakt klienta albo zmieniaj go koordynowanie po obu stronach i aktualizuj testy/README.

### `kitchen-service` (:8082, PostgreSQL `kitchen_schema`)

1. Zaprojektuj i wprowadź po angielsku encje, repozytoria, migracje/tabele oraz spójne dane startowe co najmniej dla:
   - `orders` — nagłówek zamówienia, klient/gość, adres, strefa, czasy, płatność, kwoty i status;
   - `order_items` — pozycje zamówienia, konfiguracja pizzy, dodatki i kwoty;
   - `delivery_zones` — granice odległości, opłata i minimalna wartość;
   - `kitchen_queue` — FIFO i pozycja/czas oczekiwania;
   - `kitchen_tasks` — zadania przygotowania, pieczenia i pakowania;
   - `deliveries` — trasa, strefa, przypisane zamówienia/kurier i czasy;
   - `couriers` — dane pracownika, dostępność i przypisanie do dostawy.

   Dodatkowe encje, np. `ingredients`, `menu_items` lub `addons`, dodawaj tylko tam, gdzie są potrzebne do kontroli dostępności. Nie twórz polskich nazw tabel/kolumn. Nie przenoś danych klientów do schematu kuchni bez określonej potrzeby; użyj `customerId` jako identyfikatora zewnętrznego i zachowaj granicę odpowiedzialności serwisów.

2. Skonfiguruj Spring Security jako resource server dla JWT HS256, używając dokładnie wspólnego `JWT_SECRET`, issuer/claims zgodnych z `client-service` i krótkotrwałego tokenu serwisowego `CLIENT_SERVICE`. Autoryzuj role aplikacji `CUSTOMER`, `COOK`, `DISPATCHER`, `COURIER`; dostęp klienta do zamówienia sprawdzaj względem `sub`, nie parametru `customerId`. CORS dopasuj do `FRONTEND_ORIGIN`.

3. Zaimplementuj kontrakt przyjmowania zamówień z tabeli powyżej. Dodaj walidację DTO, transakcję obejmującą zapis zamówienia i pozycji oraz ochronę przed częściowym zapisem. Numer zamówienia powinien być stabilny i czytelny (np. `PZ-204`). Integrację weryfikuj testem kontraktowym, nie tylko przez kompilację.

4. Zaimplementuj kolejkę FIFO, ręczną korektę liczby pizz stacjonarnych, ograniczenie pieca do 4 pizz/cykl 8 min, czas pakowania, estymację oczekiwania i łączny ETA. Udokumentuj wzór, sposób zaokrąglania, moment pobrania liczby aktywnych pizz i wpływ nowych zamówień; testuj dokładne granice 0/1/4/5/8/9 pizz oraz obciążenie już istniejącej kolejki.

5. Wymuś przejścia stanów w serwisie domenowym, nie tylko w UI: `NEW -> ACCEPTED -> PREPARING -> BAKING -> READY -> IN_DELIVERY -> DELIVERED`; `CANCELLED` tylko przed `PREPARING`. Odrzucaj nielegalne przejścia czytelnym statusem HTTP i nie dopuszczaj do wyścigów w równoległych aktualizacjach.

6. Wysyłaj zmiany statusów do klienta przez SSE z `SseEmitter`. Wybierz stabilny endpoint, np. `GET /api/kitchen/orders/{orderNumber}/events` (wymaga uzgodnienia z frontendowym `/status/:numer`), wysyłaj zdarzenia JSON zawierające numer, status, timestamp i dane ETA. Obsłuż heartbeat/timeout, callbacki `onCompletion`/`onTimeout`/`onError`, bezpieczne usuwanie zamkniętych emitterów i brak wycieku pamięci. Autoryzuj podgląd statusu jako właściciel albo według jawnie uzgodnionego, niezgadywalnego mechanizmu śledzenia.

7. Panel kucharza: pobieranie kolejki FIFO, rozpoczęcie i aktualizacja zadań, ręczna korekta pizz lokalu oraz zarządzanie dostępnością składników/dodatków. Po zmianie dostępności odśwież cache menu klienta przez uzgodniony endpoint/event; nie zakładaj bezpośredniego dostępu do cache drugiego procesu.

8. Panel dyspozytora: przypisanie wolnego kuriera do 1–3 gotowych zamówień z tej samej strefy, pobranie czasu jazdy przez OpenRouteService z limitem czasu i czytelnym fallbackiem, atomowa zmiana dostawy/zamówień na `IN_DELIVERY` i kuriera na zajętego. Panel kuriera ma pokazywać przypisane dostawy, pozwalać potwierdzić `DELIVERED` i zwalniać kuriera dopiero po zakończeniu całego kursu. Wszystkie sprawdzenia dostępności i przypisania wykonuj transakcyjnie.

### Frontend Angular + Tailwind (:4200)

- Zachowaj Angular standalone, routing i Tailwind używane przez istniejący szkielet; sprawdź `frontend/package.json` i `frontend/src/app/`. Aktualnie jest to głównie ekran startowy, nie kompletna aplikacja.
- Wydziel typowane modele/DTO i serwisy HTTP dla menu, auth, koszyka, dostaw, adresów i zamówień. URL API powinien być konfigurowalny per środowisko/build; nie wpisuj sekretów do bundla.
- Widoki klienta:
  1. katalog menu z kategoriami i stanem dostępności;
  2. modal konfiguratora pizzy (rozmiar, ciasto, maksymalnie 4 dodatki, aktualna cena);
  3. koszyk z kodem rabatowym, sumą, opłatą i wymaganym minimum;
  4. formularz adresu, kontrola strefy, widoczny komunikat fallbacku mapy i składanie zamówienia;
  5. śledzenie `/status/:numer` po SSE przez `EventSource` z obsługą reconnect/error/końcowego statusu; dopasuj endpoint i format zdarzenia z kitchen-service;
  6. historia zamówień zalogowanego klienta.
- Widoki pracowników: logowanie oraz osobne panele dla `COOK`, `DISPATCHER` i `COURIER`. Zabezpiecz routing w UI, ale traktuj backend jako jedyne źródło autoryzacji.
- Zapewnij RWD, dostępne formularze/komunikaty, stany ładowania/błędów, brak poziomego przewijania na telefonie i desktopie. Testuj wąski viewport i podstawowe przepływy klawiaturą.
- JWT przechowuj i odnawiaj/kończ zgodnie z przyjętym modelem zagrożeń; unikaj długotrwałego przechowywania w `localStorage`, jeśli można użyć bezpieczniejszego rozwiązania. Nie loguj tokenów ani danych osobowych.

### Testy, dokumentacja i odbiór

- Dodawaj testy jednostkowe logiki domenowej, integracyjne repozytoriów/API oraz testy kontraktowe client–kitchen. Obowiązkowo pokryj role i własność zasobów, prawidłowe i błędne przejścia statusów, kolejkę/piec, anulowanie, przypisania kurierów, awarie mapy/SSE i obsługę błędów.
- Utrzymaj automatyczny test wymagania niefunkcjonalnego menu/koszyka: pomiar odpowiedzi z cache, kontrolowane warunki pomiaru, udokumentowana metoda i próg `< 200 ms`; unikaj testu opartego wyłącznie na przypadkowym czasie pojedynczego żądania.
- Aktualizuj `README.md`: architektura, endpointy i DTO, przykładowe konta/hasła lokalne, wymagane zmienne `.env`, porty, testy, działanie fallbacku i ograniczenia/decyzje biznesowe.
- Przed oddaniem uruchom `docker compose config --quiet`, `docker compose build --no-cache`, `docker compose up --build -d`, zweryfikuj `docker compose ps`, oba healthchecki, połączenie z PostgreSQL, przepływ klient–kuchnia i frontend na porcie 4200. Zapisz wyniki testów bez sekretów.
- Ręczna checklista: rejestracja/logowanie i role; filtr menu oraz niedostępne pozycje; konfiguracja 0/4/5 dodatków; aktywny/nieaktywny kupon i zbyt niska kwota; wszystkie granice stref i powyżej 10 km; niedostępne map API; złożenie zamówienia i historia; FIFO, piec i anulowanie; emisja/status SSE; przydział 1/3 zamówień z jednej strefy, zajęty kurier, potwierdzenie dostawy i zwolnienie; widoki mobilne.

## Zasady pracy dla kontynuacji

- Przed każdym nowym zakresem sprawdź `git status`, `git branch` i `git log`; zaktualizuj lokalny `main` z upstreamu, a następnie utwórz osobny branch roboczy od aktualnego `main` (np. `feat/kitchen-domain`, `feat/kitchen-security`, `feat/kitchen-queue-sse`, `feat/dispatch-courier`, `feat/frontend-customer`, `feat/frontend-staff`, `test/e2e-compose`).
- Wprowadzaj **małe, częste, atomowe commity na bieżąco po każdym ukończonym podzadaniu**. Przykładowo osobno: model/migracje, security/JWT, logika kolejki/SSE, dyspozytor/kurier, poszczególne widoki frontendu oraz ich testy. Nie odkładaj zmian do końca etapu i nie grupuj ich w 1–2 gigantyczne commity. Każdy commit ma mieć jeden sprawdzalny cel, przejść najbliższe właściwe testy i nie zawierać sekretów.
- Przed commitem sprawdź `git diff --check`, `git diff --cached`, nazwy plików i treść wiadomości. Używaj stylu repozytorium: krótkie angielskie komunikaty w formie polecenia, np. `Add kitchen order entities`. Nie dodawaj do wiadomości ani plików dodatkowych deklaracji współautorstwa lub pochodzenia pracy.
- Nie commituj `.env`, tokenów, haseł produkcyjnych, kluczy ORS ani wygenerowanych `target/`, `node_modules/` i `dist/`. Nie wykonuj pushu ani merge do `main` bez wyraźnej zgody właściciela; lokalne commity na branchu roboczym są oczekiwane.
- Po każdym małym podzadaniu uruchom test obejmujący jego zachowanie, zrób commit, a następnie przejdź do następnego. Na końcu etapu uruchom pełne testy/build i zgłoś wynik oraz ograniczenia.

## Prompt startowy dla agenta na drugim komputerze

```text
Kontynuuj wdrożenie PizzaFlow w tym repozytorium. Najpierw dokładnie przeczytaj HANDOFF.md, README.md oraz dokumenty PDF w docs/ (Etap I, Etap II i wytyczne PSI), a następnie sprawdź aktualny git status, branch, log i strukturę plików. HANDOFF opisuje stan bazowy — jeśli repozytorium ma nowsze commity, traktuj kod i Git jako źródło prawdy i zaktualizuj plan.

Używaj wyłącznie angielskich nazw w kodzie, plikach domenowych, API/DTO oraz tabelach/kolumnach bazodanowych (z zachowaniem schematów client_schema i kitchen_schema oraz spójności z kontraktem client-service). Zrealizuj brakującą domenę kitchen-service na :8082, frontend Angular/Tailwind na :4200, testy (w tym test wymagania niefunkcjonalnego), dokumentację i weryfikację pełnego Docker Compose.

Jeśli podczas pracy zauważysz błędy, braki lub nieścisłości w istniejącym kodzie (np. w client-service, kontraktach DTO, konfiguracji lub skryptach), popraw je — nie traktuj istniejącego kodu jako nienaruszalnego, jeśli zawiera bugi. Jednocześnie nie kasuj i nie nadpisuj cudzych niezatwierdzonych zmian w katalogu roboczym bez ustalenia ich przeznaczenia, nie usuwaj wolumenu postgres_data i nie używaj sekretów z lokalnego .env w plikach, logach ani promptach.

Dla każdego nowego zakresu twórz osobny branch roboczy od zaktualizowanego main. Rób małe, częste, atomowe commity na bieżąco po KAŻDYM ukończonym podzadaniu (osobno m.in. poprawki błędów jeśli wystąpią, model/tabele, security/JWT, logika kolejki/SSE, dyspozytor/kurier, kolejne widoki frontendu oraz testy). Nie odkładaj commitów na koniec etapu i nie grupuj całego zakresu w 1–2 duże commity. Przed każdym commitem uruchom odpowiednie testy, przejrzyj staged diff i upewnij się, że nie ma sekretów ani żadnych dopisków o współautorstwie AI ("Co-authored-by: Copilot" itp.) w commitach, kodzie ani dokumentacji.

Nie scalaj branchy roboczych do main ani nie rób pusha bez wyraźnej zgody. Pracuj krok po kroku, weryfikuj zmiany testami i aktualizuj README.md / HANDOFF.md, gdy zmienią się kontrakty lub stan projektu.
```
