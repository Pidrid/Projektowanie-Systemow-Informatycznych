package pl.pizzaflow.client.order;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.client.cart.CartLineResponse;

@Component
public class KitchenServiceClient {

    private final RestClient restClient;
    private final ClientServiceTokenProvider tokenProvider;

    public KitchenServiceClient(
            @Qualifier("kitchenRestClient") RestClient restClient,
            ClientServiceTokenProvider tokenProvider) {
        this.restClient = restClient;
        this.tokenProvider = tokenProvider;
    }

    public KitchenQueueEstimate getQueueEstimate(int pizzaCount, String callerToken) {
        try {
            KitchenQueueEstimate response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/kitchen/queue/estimate")
                            .queryParam("pizzaCount", pizzaCount)
                            .build())
                    .headers(headers -> headers.setBearerAuth(resolveToken(callerToken)))
                    .retrieve()
                    .body(KitchenQueueEstimate.class);
            if (response == null || response.waitingMinutes() == null || response.waitingMinutes() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Kitchen service returned an invalid queue estimate");
            }
            return response;
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    public KitchenOrderResponse createOrder(KitchenOrderRequest request, String callerToken) {
        try {
            KitchenOrderResponse response = restClient.post()
                    .uri("/api/kitchen/orders")
                    .headers(headers -> headers.setBearerAuth(resolveToken(callerToken)))
                    .body(request)
                    .retrieve()
                    .body(KitchenOrderResponse.class);
            if (response == null || response.orderNumber() == null || response.orderNumber().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Kitchen service returned no order number");
            }
            return response;
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    public List<OrderHistoryItem> getCustomerOrders(Long customerId, String callerToken) {
        try {
            List<OrderHistoryItem> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/kitchen/orders")
                            .queryParam("customerId", customerId)
                            .build())
                    .headers(headers -> headers.setBearerAuth(resolveToken(callerToken)))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Kitchen service returned an invalid order history");
            }
            return List.copyOf(response);
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "Kitchen service is currently unavailable");
    }

    private String resolveToken(String callerToken) {
        return callerToken == null || callerToken.isBlank()
                ? tokenProvider.issueToken()
                : callerToken;
    }

    public record KitchenQueueEstimate(Integer waitingMinutes) {
    }

    public record KitchenOrderRequest(
            Long customerId,
            String customerName,
            String customerEmail,
            String customerPhone,
            DeliveryAddress deliveryAddress,
            int deliveryZoneCode,
            java.math.BigDecimal distanceKm,
            int routeMinutes,
            int estimatedDeliveryMinutes,
            String paymentMethod,
            String paymentStatus,
            java.math.BigDecimal subtotal,
            java.math.BigDecimal discount,
            java.math.BigDecimal deliveryFee,
            java.math.BigDecimal total,
            String couponCode,
            String customerNotes,
            List<KitchenOrderLine> items) {
    }

    public record DeliveryAddress(
            String street,
            String houseNumber,
            String apartmentNumber,
            String postalCode,
            String city,
            java.math.BigDecimal latitude,
            java.math.BigDecimal longitude) {
    }

    public record KitchenOrderLine(
            Long menuItemId,
            String name,
            String category,
            int quantity,
            String size,
            String dough,
            List<String> addons,
            java.math.BigDecimal unitPrice,
            java.math.BigDecimal lineTotal) {

        public static KitchenOrderLine from(CartLineResponse line) {
            return new KitchenOrderLine(
                    line.menuItemId(),
                    line.name(),
                    line.category().name(),
                    line.quantity(),
                    line.size() == null ? null : line.size().name(),
                    line.dough() == null ? null : line.dough().name(),
                    line.addons().stream().map(addon -> addon.name()).toList(),
                    line.unitPrice(),
                    line.lineTotal());
        }
    }

    public record KitchenOrderResponse(
            Long orderId,
            String orderNumber,
            String status,
            Integer estimatedDeliveryMinutes,
            String trackingToken) {

        public KitchenOrderResponse(
                Long orderId,
                String orderNumber,
                String status,
                Integer estimatedDeliveryMinutes) {
            this(orderId, orderNumber, status, estimatedDeliveryMinutes, null);
        }
    }
}
