package pl.pizzaflow.client.delivery;

import java.math.BigDecimal;

public record DeliveryEstimateResponse(
        int zoneCode,
        BigDecimal distanceKm,
        Integer routeMinutes,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal deliveryFee,
        BigDecimal minimumOrderAmount,
        boolean fallbackUsed,
        String message) {
}
