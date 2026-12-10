package pl.pizzaflow.kitchen.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import pl.pizzaflow.kitchen.delivery.Delivery;

@Entity
@Table(name = "orders")
public class KitchenOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 32)
    private String orderNumber;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "customer_name", nullable = false, length = 160)
    private String customerName;

    @Column(name = "customer_email", length = 160)
    private String customerEmail;

    @Column(name = "customer_phone", nullable = false, length = 32)
    private String customerPhone;

    @Column(name = "delivery_street", nullable = false, length = 160)
    private String deliveryStreet;

    @Column(name = "delivery_house_number", nullable = false, length = 32)
    private String deliveryHouseNumber;

    @Column(name = "delivery_apartment_number", length = 32)
    private String deliveryApartmentNumber;

    @Column(name = "delivery_postal_code", nullable = false, length = 16)
    private String deliveryPostalCode;

    @Column(name = "delivery_city", nullable = false, length = 100)
    private String deliveryCity;

    @Column(name = "delivery_latitude", precision = 10, scale = 7)
    private BigDecimal deliveryLatitude;

    @Column(name = "delivery_longitude", precision = 10, scale = 7)
    private BigDecimal deliveryLongitude;

    @Column(name = "delivery_zone_code", nullable = false)
    private int deliveryZoneCode;

    @Column(name = "distance_km", precision = 8, scale = 3)
    private BigDecimal distanceKm;

    @Column(name = "route_minutes", nullable = false)
    private int routeMinutes;

    @Column(name = "estimated_delivery_minutes", nullable = false)
    private int estimatedDeliveryMinutes;

    @Column(name = "payment_method", nullable = false, length = 32)
    private String paymentMethod;

    @Column(name = "payment_status", nullable = false, length = 32)
    private String paymentStatus;

    @Column(name = "subtotal", nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount", nullable = false, precision = 10, scale = 2)
    private BigDecimal discount;

    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryFee;

    @Column(name = "total", nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(name = "coupon_code", length = 64)
    private String couponCode;

    @Column(name = "customer_notes", length = 500)
    private String customerNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private OrderStatus status;

    @Column(name = "tracking_token", nullable = false, length = 64)
    private String trackingToken;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<KitchenOrderItem> items = new ArrayList<>();

    @Version
    private Long version;

    protected KitchenOrder() {
    }

    public KitchenOrder(
            String orderNumber,
            Long customerId,
            String customerName,
            String customerEmail,
            String customerPhone,
            String deliveryStreet,
            String deliveryHouseNumber,
            String deliveryApartmentNumber,
            String deliveryPostalCode,
            String deliveryCity,
            BigDecimal deliveryLatitude,
            BigDecimal deliveryLongitude,
            int deliveryZoneCode,
            BigDecimal distanceKm,
            int routeMinutes,
            int estimatedDeliveryMinutes,
            String paymentMethod,
            String paymentStatus,
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal deliveryFee,
            BigDecimal total,
            String couponCode,
            String customerNotes,
            OrderStatus status,
            String trackingToken) {
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.customerPhone = customerPhone;
        this.deliveryStreet = deliveryStreet;
        this.deliveryHouseNumber = deliveryHouseNumber;
        this.deliveryApartmentNumber = deliveryApartmentNumber;
        this.deliveryPostalCode = deliveryPostalCode;
        this.deliveryCity = deliveryCity;
        this.deliveryLatitude = deliveryLatitude;
        this.deliveryLongitude = deliveryLongitude;
        this.deliveryZoneCode = deliveryZoneCode;
        this.distanceKm = distanceKm;
        this.routeMinutes = routeMinutes;
        this.estimatedDeliveryMinutes = estimatedDeliveryMinutes;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.subtotal = subtotal;
        this.discount = discount;
        this.deliveryFee = deliveryFee;
        this.total = total;
        this.couponCode = couponCode;
        this.customerNotes = customerNotes;
        this.status = status;
        this.trackingToken = trackingToken;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.placedAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void addItem(KitchenOrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getDeliveryStreet() {
        return deliveryStreet;
    }

    public String getDeliveryHouseNumber() {
        return deliveryHouseNumber;
    }

    public String getDeliveryApartmentNumber() {
        return deliveryApartmentNumber;
    }

    public String getDeliveryPostalCode() {
        return deliveryPostalCode;
    }

    public String getDeliveryCity() {
        return deliveryCity;
    }

    public BigDecimal getDeliveryLatitude() {
        return deliveryLatitude;
    }

    public BigDecimal getDeliveryLongitude() {
        return deliveryLongitude;
    }

    public int getDeliveryZoneCode() {
        return deliveryZoneCode;
    }

    public BigDecimal getDistanceKm() {
        return distanceKm;
    }

    public int getRouteMinutes() {
        return routeMinutes;
    }

    public int getEstimatedDeliveryMinutes() {
        return estimatedDeliveryMinutes;
    }

    public void setEstimatedDeliveryMinutes(int estimatedDeliveryMinutes) {
        this.estimatedDeliveryMinutes = estimatedDeliveryMinutes;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public String getCustomerNotes() {
        return customerNotes;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getTrackingToken() {
        return trackingToken;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public void setDelivery(Delivery delivery) {
        this.delivery = delivery;
    }

    public List<KitchenOrderItem> getItems() {
        return items;
    }

    public Long getVersion() {
        return version;
    }
}
