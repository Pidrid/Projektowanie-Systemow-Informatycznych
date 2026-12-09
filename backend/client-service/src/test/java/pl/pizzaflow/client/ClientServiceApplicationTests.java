package pl.pizzaflow.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import pl.pizzaflow.client.auth.AuthResponse;
import pl.pizzaflow.client.auth.LoginRequest;
import pl.pizzaflow.client.auth.RegistrationRequest;
import pl.pizzaflow.client.menu.MenuCategory;
import pl.pizzaflow.client.menu.MenuItemResponse;
import pl.pizzaflow.client.menu.MenuResponse;
import pl.pizzaflow.client.order.KitchenServiceClient;
import pl.pizzaflow.client.order.OrderHistoryItem;
import pl.pizzaflow.client.user.AccountRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClientServiceApplicationTests {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private KitchenServiceClient kitchenServiceClient;

    @Test
    void healthEndpointReportsServiceUp() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);
        JsonNode body = objectMapper.readTree(response.getBody());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body.path("status").asText()).isEqualTo("UP");
    }

    @Test
    void seededAccountsHaveBcryptPasswordsAndReceiveRoleClaims() {
        var account = accountRepository.findByLoginIgnoreCase("customer").orElseThrow();
        assertThat(account.getPasswordHash()).startsWith("$2a$");
        assertThat(passwordEncoder.matches("PizzaFlow!Customer2026", account.getPasswordHash())).isTrue();

        AuthResponse response = login("customer", "PizzaFlow!Customer2026");
        var jwt = jwtDecoder.decode(response.accessToken());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("CUSTOMER");
        assertThat(jwt.getClaimAsString("userId")).isEqualTo(account.getUser().getId().toString());
    }

    @Test
    void registrationCreatesCustomerAccountAndReturnsBearerToken() {
        RegistrationRequest request = new RegistrationRequest(
                "New Customer",
                "new.customer@pizzaflow.local",
                "500123123",
                "new-customer",
                "StrongPassword!2026");

        ResponseEntity<AuthResponse> response =
                restTemplate.postForEntity("/api/client/auth/register", request, AuthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().role()).isEqualTo("CUSTOMER");
        assertThat(jwtDecoder.decode(response.getBody().accessToken()).getClaimAsString("role"))
                .isEqualTo("CUSTOMER");
    }

    @Test
    void menuFiltersByCategoryAndCacheIsEvictedForStaffAvailabilityChanges() throws Exception {
        MenuResponse pizzas = getMenu(MenuCategory.PIZZA, true);
        assertThat(pizzas.items()).hasSize(4);
        assertThat(pizzas.addons()).hasSize(5);
        MenuItemResponse target = pizzas.items().getFirst();
        Long addonId = pizzas.addons().getFirst().id();
        String customerToken = login("customer", "PizzaFlow!Customer2026").accessToken();

        mockMvc.perform(patch("/api/client/menu/{id}/availability", target.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":false}"))
                .andExpect(status().isForbidden());

        String cookToken = login("cook", "PizzaFlow!Cook2026").accessToken();
        patchAvailability(target.id(), false, cookToken);
        assertThat(getMenu(MenuCategory.PIZZA, true).items())
                .noneMatch(item -> item.id().equals(target.id()));

        patchAvailability(target.id(), true, cookToken);
        assertThat(getMenu(MenuCategory.PIZZA, true).items())
                .anyMatch(item -> item.id().equals(target.id()));

        patchAddonAvailability(addonId, false, cookToken);
        assertThat(getMenu(MenuCategory.PIZZA, true).addons())
                .noneMatch(addon -> addon.id().equals(addonId));
        patchAddonAvailability(addonId, true, cookToken);
        assertThat(getMenu(MenuCategory.PIZZA, true).addons())
                .anyMatch(addon -> addon.id().equals(addonId));
    }

    @Test
    void pizzaConfigurationAddsSurchargesAndRejectsMoreThanFourAddons() throws Exception {
        MenuResponse menu = getMenu(MenuCategory.PIZZA, true);
        Long pizzaId = menu.items().stream()
                .filter(item -> item.name().equals("Pepperoni"))
                .findFirst()
                .orElseThrow()
                .id();
        List<Long> fourAddons = menu.addons().stream().limit(4).map(addon -> addon.id()).toList();
        Map<String, Object> configuration = Map.of(
                "menuItemId", pizzaId,
                "size", "MEDIUM",
                "dough", "THICK",
                "addonIds", fourAddons);

        MvcResult result = mockMvc.perform(post("/api/client/menu/configurations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(configuration)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(response.path("unitPrice").decimalValue()).isEqualByComparingTo("57.00");

        Map<String, Object> invalidConfiguration = Map.of(
                "menuItemId", pizzaId,
                "size", "MEDIUM",
                "dough", "THICK",
                "addonIds", menu.addons().stream().map(addon -> addon.id()).toList());
        mockMvc.perform(post("/api/client/menu/configurations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidConfiguration)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cartAppliesOnlyActiveCouponsAndEnforcesZoneMinimumAfterDiscount() throws Exception {
        MenuItemResponse pepperoni = getMenu(MenuCategory.PIZZA, true).items().stream()
                .filter(item -> item.name().equals("Pepperoni"))
                .findFirst()
                .orElseThrow();
        Map<String, Object> cart = Map.of(
                "items", List.of(Map.of(
                        "menuItemId", pepperoni.id(),
                        "quantity", 2,
                        "size", "MEDIUM",
                        "dough", "CLASSIC",
                        "addonIds", List.of())),
                "couponCode", "STUDENT15",
                "deliveryZoneCode", 1);
        MvcResult result = mockMvc.perform(post("/api/client/cart/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cart)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());

        assertThat(response.path("subtotal").asDouble()).isEqualTo(78.0);
        assertThat(response.path("discount").asDouble()).isEqualTo(11.7);
        assertThat(response.path("meetsMinimumOrder").asBoolean()).isTrue();

        Map<String, Object> belowMinimumCart = Map.of(
                "items", List.of(Map.of(
                        "menuItemId", pepperoni.id(),
                        "quantity", 1,
                        "size", "MEDIUM",
                        "dough", "CLASSIC")),
                "couponCode", "STUDENT15",
                "deliveryZoneCode", 1);
        MvcResult belowMinimumResult = mockMvc.perform(post("/api/client/cart/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(belowMinimumCart)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(belowMinimumResult.getResponse().getContentAsString())
                        .path("meetsMinimumOrder")
                        .asBoolean())
                .isFalse();

        Map<String, Object> inactiveCouponCart = Map.of(
                "items", List.of(Map.of(
                        "menuItemId", pepperoni.id(),
                        "quantity", 2,
                        "size", "MEDIUM",
                        "dough", "CLASSIC")),
                "couponCode", "OLD20",
                "deliveryZoneCode", 1);
        mockMvc.perform(post("/api/client/cart/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inactiveCouponCart)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deliveryEstimateReturnsExplicitFallbackWhenMapCredentialsAreMissing() throws Exception {
        Map<String, String> address = Map.of(
                "street", "Testowa",
                "houseNumber", "1",
                "postalCode", "50-001",
                "city", "Wroclaw");

        MvcResult result = mockMvc.perform(post("/api/client/delivery/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(address)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(response.path("zoneCode").asInt()).isEqualTo(1);
        assertThat(response.path("fallbackUsed").asBoolean()).isTrue();
        assertThat(response.path("message").asText()).contains("zweryfikuj adres");
    }

    @Test
    void authenticatedOrderIsValidatedAndForwardedToKitchen() throws Exception {
        String customerToken = login("customer", "PizzaFlow!Customer2026").accessToken();
        MenuItemResponse pepperoni = getMenu(MenuCategory.PIZZA, true).items().stream()
                .filter(item -> item.name().equals("Pepperoni"))
                .findFirst()
                .orElseThrow();
        when(kitchenServiceClient.getQueueEstimate(1, customerToken))
                .thenReturn(new KitchenServiceClient.KitchenQueueEstimate(8));
        when(kitchenServiceClient.createOrder(any(), eq(customerToken)))
                .thenReturn(new KitchenServiceClient.KitchenOrderResponse(204L, "PZ-204", "NEW", null));
        Map<String, Object> orderRequest = Map.of(
                "items", List.of(Map.of(
                        "menuItemId", pepperoni.id(),
                        "quantity", 1,
                        "size", "MEDIUM",
                        "dough", "CLASSIC")),
                "deliveryAddress", Map.of(
                        "street", "Testowa",
                        "houseNumber", "1",
                        "postalCode", "50-001",
                        "city", "Wroclaw"),
                "paymentMethod", "CASH");

        MvcResult result = mockMvc.perform(post("/api/client/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(response.path("orderNumber").asText()).isEqualTo("#PZ-204");
        assertThat(response.path("estimatedDeliveryMinutes").asInt()).isEqualTo(20);
        assertThat(response.path("fallbackEstimate").asBoolean()).isTrue();
        verify(kitchenServiceClient).createOrder(any(), eq(customerToken));
    }

    @Test
    void orderHistoryDelegatesForTheAuthenticatedCustomer() throws Exception {
        String customerToken = login("customer", "PizzaFlow!Customer2026").accessToken();
        when(kitchenServiceClient.getCustomerOrders(any(), eq(customerToken)))
                .thenReturn(List.of(new OrderHistoryItem(
                        204L,
                        "#PZ-204",
                        "NEW",
                        java.time.Instant.parse("2026-01-01T10:00:00Z"),
                        new java.math.BigDecimal("45.00"),
                        20)));

        MvcResult result = mockMvc.perform(get("/api/client/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(response.get(0).path("orderNumber").asText()).isEqualTo("#PZ-204");
        verify(kitchenServiceClient).getCustomerOrders(any(), eq(customerToken));
    }

    @Test
    void configuredCorsOriginIsAllowed() throws Exception {
        mockMvc.perform(options("/api/client/addresses")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));
    }

    @Test
    void cachedMenuAverageResponseMeetsTheTwoHundredMillisecondTarget() {
        getMenu(MenuCategory.PIZZA, true);
        long start = System.nanoTime();
        for (int request = 0; request < 20; request++) {
            getMenu(MenuCategory.PIZZA, true);
        }
        double averageMilliseconds = (System.nanoTime() - start) / 20.0 / 1_000_000.0;

        assertThat(averageMilliseconds).isLessThan(200.0);
    }

    private AuthResponse login(String login, String password) {
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/client/auth/login",
                new LoginRequest(login, password),
                AuthResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private MenuResponse getMenu(MenuCategory category, boolean available) {
        return restTemplate.getForObject(
                "/api/client/menu?category={category}&available={available}",
                MenuResponse.class,
                category,
                available);
    }

    private void patchAvailability(Long id, boolean available, String token) throws Exception {
        mockMvc.perform(patch("/api/client/menu/{id}/availability", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("available", available))))
                .andExpect(status().isOk());
    }

    private void patchAddonAvailability(Long id, boolean available, String token) throws Exception {
        mockMvc.perform(patch("/api/client/menu/addons/{id}/availability", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("available", available))))
                .andExpect(status().isOk());
    }
}
