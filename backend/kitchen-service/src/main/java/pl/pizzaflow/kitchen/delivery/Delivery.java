package pl.pizzaflow.kitchen.delivery;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import pl.pizzaflow.kitchen.order.KitchenOrder;

@Entity
@Table(name = "deliveries")
public class Delivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "courier_id", nullable = false)
    private Courier courier;

    @Column(name = "delivery_zone_code", nullable = false)
    private int deliveryZoneCode;

    @Column(name = "estimated_route_minutes", nullable = false)
    private int estimatedRouteMinutes;

    @Column(name = "fallback_used", nullable = false)
    private boolean fallbackUsed;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private DeliveryStatus status;

    @Column(name = "dispatched_at", nullable = false, updatable = false)
    private Instant dispatchedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @OneToMany(mappedBy = "delivery")
    private List<KitchenOrder> orders = new ArrayList<>();

    @Version
    private Long version;

    protected Delivery() {
    }

    public Delivery(
            Courier courier,
            int deliveryZoneCode,
            int estimatedRouteMinutes,
            boolean fallbackUsed,
            DeliveryStatus status,
            Instant dispatchedAt) {
        this.courier = courier;
        this.deliveryZoneCode = deliveryZoneCode;
        this.estimatedRouteMinutes = estimatedRouteMinutes;
        this.fallbackUsed = fallbackUsed;
        this.status = status;
        this.dispatchedAt = dispatchedAt;
    }

    public Long getId() {
        return id;
    }

    public Courier getCourier() {
        return courier;
    }

    public int getDeliveryZoneCode() {
        return deliveryZoneCode;
    }

    public int getEstimatedRouteMinutes() {
        return estimatedRouteMinutes;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
    }

    public Instant getDispatchedAt() {
        return dispatchedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public List<KitchenOrder> getOrders() {
        return orders;
    }

    public Long getVersion() {
        return version;
    }
}
