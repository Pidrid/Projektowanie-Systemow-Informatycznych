package pl.pizzaflow.kitchen.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class KitchenOrderDtos {

    private KitchenOrderDtos() {
    }

    public record KitchenQueueEstimate(Integer waitingMinutes) {
    }

    public record KitchenOrderRequest(
            Long customerId,
            @NotBlank String customerName,
            String customerEmail,
            @NotBlank String customerPhone,
            @NotNull @Valid DeliveryAddress deliveryAddress,
            @Min(1) int deliveryZoneCode,
            BigDecimal distanceKm,
            @Min(0) int routeMinutes,
            @Min(0) int estimatedDeliveryMinutes,
            @NotBlank String paymentMethod,
            @NotBlank String paymentStatus,
            @NotNull @DecimalMin("0.00") BigDecimal subtotal,
            @NotNull @DecimalMin("0.00") BigDecimal discount,
            @NotNull @DecimalMin("0.00") BigDecimal deliveryFee,
            @NotNull @DecimalMin("0.00") BigDecimal total,
            String couponCode,
            String customerNotes,
            @NotEmpty @Valid List<KitchenOrderLine> items) {
    }

    public record DeliveryAddress(
            @NotBlank String street,
            @NotBlank String houseNumber,
            String apartmentNumber,
            @NotBlank String postalCode,
            @NotBlank String city,
            BigDecimal latitude,
            BigDecimal longitude) {
    }

    public record KitchenOrderLine(
            @NotNull Long menuItemId,
            @NotBlank String name,
            @NotBlank String category,
            @Min(1) int quantity,
            String size,
            String dough,
            List<String> addons,
            @NotNull @DecimalMin("0.00") BigDecimal unitPrice,
            @NotNull @DecimalMin("0.00") BigDecimal lineTotal) {
    }

    public record KitchenOrderResponse(
            Long orderId,
            String orderNumber,
            String status,
            Integer estimatedDeliveryMinutes,
            String trackingToken) {
    }

    public record OrderHistoryItem(
            Long orderId,
            String orderNumber,
            String status,
            Instant placedAt,
            BigDecimal total,
            Integer estimatedDeliveryMinutes) {

        public static OrderHistoryItem from(KitchenOrder order) {
            return new OrderHistoryItem(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getStatus().name(),
                    order.getPlacedAt(),
                    order.getTotal(),
                    order.getEstimatedDeliveryMinutes());
        }
    }

    public record OrderStatusResponse(
            Long orderId,
            String orderNumber,
            String status,
            int estimatedDeliveryMinutes,
            Instant updatedAt,
            String trackingToken) {

        public static OrderStatusResponse from(KitchenOrder order) {
            return new OrderStatusResponse(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getStatus().name(),
                    order.getEstimatedDeliveryMinutes(),
                    order.getUpdatedAt(),
                    order.getTrackingToken());
        }
    }
}
