package pl.pizzaflow.kitchen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import pl.pizzaflow.kitchen.delivery.Courier;
import pl.pizzaflow.kitchen.delivery.CourierRepository;
import pl.pizzaflow.kitchen.delivery.DeliveryRepository;
import pl.pizzaflow.kitchen.integration.ClientMenuSyncClient;
import pl.pizzaflow.kitchen.order.KitchenOrderRepository;
import pl.pizzaflow.kitchen.queue.KitchenQueueState;
import pl.pizzaflow.kitchen.queue.KitchenQueueStateRepository;
import pl.pizzaflow.kitchen.queue.KitchenTaskRepository;

@SpringBootTest
@AutoConfigureMockMvc
class KitchenContractAndFlowTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KitchenTaskRepository taskRepository;

    @Autowired
    private KitchenOrderRepository orderRepository;

    @Autowired
    private DeliveryRepository deliveryRepository;

    @Autowired
    private CourierRepository courierRepository;

    @Autowired
    private KitchenQueueStateRepository queueStateRepository;

    @MockitoBean
    private ClientMenuSyncClient clientMenuSyncClient;

    @Value("${app.security.jwt.secret}")
    private String jwtSecret;

    private JwtEncoder jwtEncoder;

    @BeforeEach
    void resetState() {
        jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(
                new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));

        taskRepository.deleteAll();
        orderRepository.deleteAll();
        deliveryRepository.deleteAll();

        KitchenQueueState queueState = queueStateRepository.findById(KitchenQueueState.SINGLETON_ID).orElseThrow();
        queueState.setDineInPizzaCount(0);
        queueStateRepository.save(queueState);

        List<Courier> couriers = courierRepository.findAll();
        for (Courier courier : couriers) {
            courier.setAvailable(true);
        }
        courierRepository.saveAll(couriers);
    }

    @Test
    void serviceTokenCanEstimateQueueAndCreateGuestOrderAndReadHistory() throws Exception {
        String serviceToken = serviceToken();

        MvcResult estimateResult = mockMvc.perform(get("/api/kitchen/queue/estimate")
                        .param("pizzaCount", "4")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(estimateResult.getResponse().getContentAsString())
                .path("waitingMinutes").asInt()).isEqualTo(10);

        String guestPayload = objectMapper.writeValueAsString(orderPayload(null, 1, 1));
        MvcResult createResult = mockMvc.perform(post("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(guestPayload))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        assertThat(created.path("orderNumber").asText()).startsWith("PZ-");
        assertThat(created.path("status").asText()).isEqualTo("NEW");
        assertThat(created.path("estimatedDeliveryMinutes").asInt()).isEqualTo(20);

        String customerToken = userToken("1", "CUSTOMER");
        mockMvc.perform(post("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderPayload(1L, 1, 1))))
                .andExpect(status().isCreated());

        // Customer cannot spoof another customer's ID
        mockMvc.perform(post("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderPayload(2L, 1, 1))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/kitchen/orders")
                        .param("customerId", "2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        MvcResult historyResult = mockMvc.perform(get("/api/kitchen/orders")
                        .param("customerId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode history = objectMapper.readTree(historyResult.getResponse().getContentAsString());
        assertThat(history).hasSize(1);
    }

    @Test
    void cookQueueDineInAdjustmentAndStatusTransitionsAndCancellationRulesWork() throws Exception {
        String customerToken = userToken("1", "CUSTOMER");
        String otherCustomerToken = userToken("99", "CUSTOMER");
        String cookToken = userToken("2", "COOK");

        // Customer cannot access cook endpoints
        mockMvc.perform(get("/api/kitchen/cook/queue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Create two orders (2 pizzas each = 4 total)
        JsonNode order1 = createOrder(customerToken, 1L, 2, 1);
        JsonNode order2 = createOrder(customerToken, 1L, 2, 1);
        Long order1Id = order1.path("orderId").asLong();
        String order1Number = order1.path("orderNumber").asText();
        Long order2Id = order2.path("orderId").asLong();
        String order2Number = order2.path("orderNumber").asText();

        // Adjust dine-in pizzas to 2 -> 4 active + 2 dine-in = 6 -> 18 min wait
        MvcResult dineInResult = mockMvc.perform(patch("/api/kitchen/cook/queue/dine-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dineInPizzaCount\":2}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode snapshot = objectMapper.readTree(dineInResult.getResponse().getContentAsString());
        assertThat(snapshot.path("dineInPizzaCount").asInt()).isEqualTo(2);
        assertThat(snapshot.path("estimatedNextOrderWaitingMinutes").asInt()).isEqualTo(18);
        assertThat(snapshot.path("tasks")).hasSize(2);

        // Illegal skip transition NEW -> READY
        mockMvc.perform(patch("/api/kitchen/cook/orders/{id}/status", order1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY\"}"))
                .andExpect(status().isConflict());

        // Advance order1: NEW -> ACCEPTED -> PREPARING
        transitionByCook(order1Id, "ACCEPTED", cookToken);
        transitionByCook(order1Id, "PREPARING", cookToken);

        // Cancellation after PREPARING is rejected (409)
        mockMvc.perform(post("/api/kitchen/orders/{orderNumber}/cancel", order1Number)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isConflict());

        // Another customer cannot cancel order2
        mockMvc.perform(post("/api/kitchen/orders/{orderNumber}/cancel", order2Number)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherCustomerToken))
                .andExpect(status().isForbidden());

        // Owner can cancel order2 while still NEW
        mockMvc.perform(post("/api/kitchen/orders/{orderNumber}/cancel", order2Number)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk());

        // Ingredient toggle syncs with client-service
        when(clientMenuSyncClient.syncAddonAvailability(anyLong(), anyBoolean(), anyString())).thenReturn(true);
        mockMvc.perform(patch("/api/kitchen/ingredients/1/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":false}"))
                .andExpect(status().isOk());
        verify(clientMenuSyncClient).syncAddonAvailability(1L, false, cookToken);
    }

    @Test
    void dispatcherAndCourierCompleteDeliveryLifecycleAndZoneValidation() throws Exception {
        String customerToken = userToken("1", "CUSTOMER");
        String cookToken = userToken("2", "COOK");
        String dispatcherToken = userToken("3", "DISPATCHER");
        String courierToken = userToken("4", "COURIER");

        JsonNode z1OrderA = createOrder(customerToken, 1L, 1, 1);
        JsonNode z1OrderB = createOrder(customerToken, 1L, 1, 1);
        JsonNode z2Order = createOrder(customerToken, 1L, 1, 2);

        Long idA = z1OrderA.path("orderId").asLong();
        Long idB = z1OrderB.path("orderId").asLong();
        Long idZ2 = z2Order.path("orderId").asLong();

        // Advance idA and idZ2 to READY; leave idB as NEW
        advanceToReady(idA, cookToken);
        advanceToReady(idZ2, cookToken);

        Courier demoCourier = courierRepository.findByUserId(4L).orElseThrow();

        // Mixing zones must fail (400)
        mockMvc.perform(post("/api/kitchen/dispatch/deliveries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "courierId", demoCourier.getId(),
                                "orderIds", List.of(idA, idZ2)))))
                .andExpect(status().isBadRequest());

        // Non-READY order must fail (409)
        mockMvc.perform(post("/api/kitchen/dispatch/deliveries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "courierId", demoCourier.getId(),
                                "orderIds", List.of(idA, idB)))))
                .andExpect(status().isConflict());

        // Advance idB to READY and assign both Zone 1 orders
        advanceToReady(idB, cookToken);
        MvcResult assignResult = mockMvc.perform(post("/api/kitchen/dispatch/deliveries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "courierId", demoCourier.getId(),
                                "orderIds", List.of(idA, idB)))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode delivery = objectMapper.readTree(assignResult.getResponse().getContentAsString());
        Long deliveryId = delivery.path("deliveryId").asLong();
        assertThat(delivery.path("fallbackUsed").asBoolean()).isTrue();
        assertThat(delivery.path("orders")).hasSize(2);
        assertThat(courierRepository.findById(demoCourier.getId()).orElseThrow().isAvailable()).isFalse();

        // Assigning the same busy courier again must fail (409)
        mockMvc.perform(post("/api/kitchen/dispatch/deliveries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dispatcherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "courierId", demoCourier.getId(),
                                "orderIds", List.of(idZ2)))))
                .andExpect(status().isConflict());

        // Courier lists assigned deliveries and marks first order delivered (courier still busy)
        mockMvc.perform(get("/api/kitchen/courier/deliveries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + courierToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/kitchen/courier/deliveries/{deliveryId}/orders/{orderId}/deliver", deliveryId, idA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + courierToken))
                .andExpect(status().isOk());
        assertThat(courierRepository.findById(demoCourier.getId()).orElseThrow().isAvailable()).isFalse();

        // Marking second (final) order delivered completes the trip and frees the courier
        MvcResult finalDeliver = mockMvc.perform(
                        patch("/api/kitchen/courier/deliveries/{deliveryId}/orders/{orderId}/deliver", deliveryId, idB)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + courierToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(finalDeliver.getResponse().getContentAsString())
                .path("status").asText()).isEqualTo("COMPLETED");
        assertThat(courierRepository.findById(demoCourier.getId()).orElseThrow().isAvailable()).isTrue();
    }

    @Test
    void sseEndpointEnforcesOrderOwnership() throws Exception {
        String customerToken = userToken("1", "CUSTOMER");
        String otherCustomerToken = userToken("2", "CUSTOMER");
        String orderNumber = createOrder(customerToken, 1L, 1, 1).path("orderNumber").asText();

        mockMvc.perform(get("/api/kitchen/orders/{orderNumber}/events", orderNumber))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/kitchen/orders/{orderNumber}/events", orderNumber)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherCustomerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/kitchen/orders/{orderNumber}/events", orderNumber)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM));
    }

    private JsonNode createOrder(String token, Long customerId, int pizzaQty, int zoneCode) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/kitchen/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderPayload(customerId, pizzaQty, zoneCode))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void advanceToReady(Long orderId, String cookToken) throws Exception {
        transitionByCook(orderId, "ACCEPTED", cookToken);
        transitionByCook(orderId, "PREPARING", cookToken);
        transitionByCook(orderId, "BAKING", cookToken);
        transitionByCook(orderId, "READY", cookToken);
    }

    private void transitionByCook(Long orderId, String status, String cookToken) throws Exception {
        mockMvc.perform(patch("/api/kitchen/cook/orders/{id}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    private Map<String, Object> orderPayload(Long customerId, int pizzaQty, int zoneCode) {
        Map<String, Object> address = Map.of(
                "street", "Testowa",
                "houseNumber", "1",
                "postalCode", "50-001",
                "city", "Wroclaw");
        Map<String, Object> line = Map.of(
                "menuItemId", 2L,
                "name", "Pepperoni",
                "category", "PIZZA",
                "quantity", pizzaQty,
                "size", "MEDIUM",
                "dough", "CLASSIC",
                "addons", List.of("Jalapeno"),
                "unitPrice", new BigDecimal("42.00"),
                "lineTotal", new BigDecimal("42.00").multiply(BigDecimal.valueOf(pizzaQty)));

        Map<String, Object> payload = new java.util.HashMap<>();
        if (customerId != null) {
            payload.put("customerId", customerId);
        }
        payload.put("customerName", "Customer Test");
        payload.put("customerEmail", "customer@pizzaflow.local");
        payload.put("customerPhone", "500100200");
        payload.put("deliveryAddress", address);
        payload.put("deliveryZoneCode", zoneCode);
        payload.put("distanceKm", new BigDecimal("2.500"));
        payload.put("routeMinutes", 10);
        payload.put("estimatedDeliveryMinutes", 20);
        payload.put("paymentMethod", "CASH");
        payload.put("paymentStatus", "UNPAID");
        payload.put("subtotal", new BigDecimal("42.00"));
        payload.put("discount", BigDecimal.ZERO);
        payload.put("deliveryFee", new BigDecimal("6.00"));
        payload.put("total", new BigDecimal("48.00"));
        payload.put("items", List.of(line));
        return payload;
    }

    private String userToken(String subject, String role) {
        Instant now = Instant.now();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(),
                JwtClaimsSet.builder()
                        .issuer("pizzaflow")
                        .issuedAt(now)
                        .expiresAt(now.plus(30, ChronoUnit.MINUTES))
                        .subject(subject)
                        .claim("userId", subject)
                        .claim("role", role)
                        .build())).getTokenValue();
    }

    private String serviceToken() {
        Instant now = Instant.now();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(),
                JwtClaimsSet.builder()
                        .issuer("pizzaflow")
                        .issuedAt(now)
                        .expiresAt(now.plus(2, ChronoUnit.MINUTES))
                        .subject("client-service")
                        .claim("role", "CLIENT_SERVICE")
                        .claim("service", "client-service")
                        .build())).getTokenValue();
    }
}
