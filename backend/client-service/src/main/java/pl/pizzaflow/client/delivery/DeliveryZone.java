package pl.pizzaflow.client.delivery;

import java.math.BigDecimal;
import java.util.Arrays;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public enum DeliveryZone {
    ZONE_1(1, new BigDecimal("3.00"), new BigDecimal("6.00"), new BigDecimal("35.00")),
    ZONE_2(2, new BigDecimal("6.00"), new BigDecimal("12.00"), new BigDecimal("50.00")),
    ZONE_3(3, new BigDecimal("10.00"), new BigDecimal("18.00"), new BigDecimal("75.00"));

    private final int code;
    private final BigDecimal maximumDistanceKm;
    private final BigDecimal deliveryFee;
    private final BigDecimal minimumOrderAmount;

    DeliveryZone(int code, BigDecimal maximumDistanceKm, BigDecimal deliveryFee, BigDecimal minimumOrderAmount) {
        this.code = code;
        this.maximumDistanceKm = maximumDistanceKm;
        this.deliveryFee = deliveryFee;
        this.minimumOrderAmount = minimumOrderAmount;
    }

    public int getCode() {
        return code;
    }

    public BigDecimal getMaximumDistanceKm() {
        return maximumDistanceKm;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getMinimumOrderAmount() {
        return minimumOrderAmount;
    }

    public static DeliveryZone fromDistance(BigDecimal distanceKm) {
        if (distanceKm == null || distanceKm.signum() < 0) {
            throw new IllegalArgumentException("Distance must be non-negative");
        }
        return Arrays.stream(values())
                .filter(zone -> distanceKm.compareTo(zone.maximumDistanceKm) <= 0)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "Adres znajduje się poza strefą dostawy (powyżej 10 km)"));
    }

    public static DeliveryZone fromCode(int code) {
        return Arrays.stream(values())
                .filter(zone -> zone.code == code)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nieznana strefa dostawy"));
    }
}
