package pl.pizzaflow.client.order;

import java.math.BigDecimal;

public record PlaceOrderResponse(
        String orderNumber,
        Long orderId,
        String status,
        int estimatedDeliveryMinutes,
        BigDecimal total,
        int deliveryZoneCode,
        boolean fallbackEstimate,
        String message,
        String trackingToken) {

    public PlaceOrderResponse(
            String orderNumber,
            Long orderId,
            String status,
            int estimatedDeliveryMinutes,
            BigDecimal total,
            int deliveryZoneCode,
            boolean fallbackEstimate,
            String message) {
        this(orderNumber, orderId, status, estimatedDeliveryMinutes, total, deliveryZoneCode, fallbackEstimate, message,
                null);
    }
}
