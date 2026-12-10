package pl.pizzaflow.kitchen.delivery;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "delivery_zones")
public class DeliveryZoneConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "zone_code", nullable = false, unique = true)
    private int zoneCode;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "max_distance_km", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxDistanceKm;

    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryFee;

    @Column(name = "minimum_order_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal minimumOrderAmount;

    protected DeliveryZoneConfig() {
    }

    public DeliveryZoneConfig(
            int zoneCode,
            String name,
            BigDecimal maxDistanceKm,
            BigDecimal deliveryFee,
            BigDecimal minimumOrderAmount) {
        this.zoneCode = zoneCode;
        this.name = name;
        this.maxDistanceKm = maxDistanceKm;
        this.deliveryFee = deliveryFee;
        this.minimumOrderAmount = minimumOrderAmount;
    }

    public Long getId() {
        return id;
    }

    public int getZoneCode() {
        return zoneCode;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getMaxDistanceKm() {
        return maxDistanceKm;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getMinimumOrderAmount() {
        return minimumOrderAmount;
    }
}
