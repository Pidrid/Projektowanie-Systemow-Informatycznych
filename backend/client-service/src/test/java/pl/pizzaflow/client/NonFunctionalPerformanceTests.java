package pl.pizzaflow.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import pl.pizzaflow.client.cart.CartSummary;
import pl.pizzaflow.client.menu.MenuCategory;
import pl.pizzaflow.client.menu.MenuItemResponse;
import pl.pizzaflow.client.menu.MenuResponse;
import pl.pizzaflow.client.order.KitchenServiceClient;

/**
 * Verifies non-functional requirement WNF-01:
 * average response time below 200 ms for cached menu retrieval and cart validation.
 *
 * <p>Methodology:
 * 1. Perform 5 warmup requests so Spring Cache, Jackson, and Tomcat connections are initialized.
 * 2. Measure 30 consecutive synchronous HTTP requests using {@link TestRestTemplate} and {@link System#nanoTime()}.
 * 3. Compute the arithmetic mean in milliseconds and assert it is strictly below 200.0 ms.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NonFunctionalPerformanceTests {

    private static final int WARMUP_REQUESTS = 5;
    private static final int MEASURED_REQUESTS = 30;
    private static final double TARGET_AVERAGE_MS = 200.0;

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private KitchenServiceClient kitchenServiceClient;

    @Test
    void menuAndCartEndpointsMeetTwoHundredMillisecondAverageTarget() {
        MenuResponse initialMenu = restTemplate.getForObject(
                "/api/client/menu?category={category}&available={available}",
                MenuResponse.class,
                MenuCategory.PIZZA,
                true);
        assertThat(initialMenu).isNotNull();
        MenuItemResponse pizza = initialMenu.items().getFirst();

        for (int i = 0; i < WARMUP_REQUESTS; i++) {
            restTemplate.getForObject(
                    "/api/client/menu?category={category}&available={available}",
                    MenuResponse.class,
                    MenuCategory.PIZZA,
                    true);
        }

        long menuStart = System.nanoTime();
        for (int i = 0; i < MEASURED_REQUESTS; i++) {
            ResponseEntity<MenuResponse> response = restTemplate.getForEntity(
                    "/api/client/menu?category={category}&available={available}",
                    MenuResponse.class,
                    MenuCategory.PIZZA,
                    true);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        double menuAverageMs = (System.nanoTime() - menuStart) / (double) MEASURED_REQUESTS / 1_000_000.0;
        assertThat(menuAverageMs).isLessThan(TARGET_AVERAGE_MS);

        Map<String, Object> cartPayload = Map.of(
                "items", List.of(Map.of(
                        "menuItemId", pizza.id(),
                        "quantity", 2,
                        "size", "MEDIUM",
                        "dough", "CLASSIC",
                        "addonIds", List.of())),
                "couponCode", "STUDENT15",
                "deliveryZoneCode", 1);

        for (int i = 0; i < WARMUP_REQUESTS; i++) {
            restTemplate.postForEntity("/api/client/cart/validate", cartPayload, CartSummary.class);
        }

        long cartStart = System.nanoTime();
        for (int i = 0; i < MEASURED_REQUESTS; i++) {
            ResponseEntity<CartSummary> response = restTemplate.postForEntity(
                    "/api/client/cart/validate", cartPayload, CartSummary.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        double cartAverageMs = (System.nanoTime() - cartStart) / (double) MEASURED_REQUESTS / 1_000_000.0;
        assertThat(cartAverageMs).isLessThan(TARGET_AVERAGE_MS);
    }
}
