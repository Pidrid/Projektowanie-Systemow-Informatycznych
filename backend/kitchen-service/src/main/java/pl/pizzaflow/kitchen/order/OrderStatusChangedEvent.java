package pl.pizzaflow.kitchen.order;

import java.time.Instant;

public record OrderStatusChangedEvent(
        Long orderId,
        String orderNumber,
        OrderStatus status,
        Instant timestamp,
        int estimatedDeliveryMinutes,
        int waitingMinutes) {
}
