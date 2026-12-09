package pl.pizzaflow.client.order;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderHistoryItem(
        Long orderId,
        String orderNumber,
        String status,
        Instant placedAt,
        BigDecimal total,
        Integer estimatedDeliveryMinutes) {
}
