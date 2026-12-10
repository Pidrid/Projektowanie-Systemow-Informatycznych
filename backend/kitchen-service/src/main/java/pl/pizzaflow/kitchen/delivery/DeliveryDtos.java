package pl.pizzaflow.kitchen.delivery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import pl.pizzaflow.kitchen.order.KitchenOrder;

public final class DeliveryDtos {

    private DeliveryDtos() {
    }

    public record CourierView(Long id, Long userId, String fullName, String phone, boolean available) {
        public static CourierView from(Courier courier) {
            return new CourierView(
                    courier.getId(),
                    courier.getUserId(),
                    courier.getFullName(),
                    courier.getPhone(),
                    courier.isAvailable());
        }
    }

    public record ReadyOrderView(
            Long orderId,
            String orderNumber,
            int deliveryZoneCode,
            String street,
            String houseNumber,
            String apartmentNumber,
            String postalCode,
            String city,
            BigDecimal distanceKm,
            int routeMinutes,
            BigDecimal total,
            Instant placedAt) {

        public static ReadyOrderView from(KitchenOrder order) {
            return new ReadyOrderView(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getDeliveryZoneCode(),
                    order.getDeliveryStreet(),
                    order.getDeliveryHouseNumber(),
                    order.getDeliveryApartmentNumber(),
                    order.getDeliveryPostalCode(),
                    order.getDeliveryCity(),
                    order.getDistanceKm(),
                    order.getRouteMinutes(),
                    order.getTotal(),
                    order.getPlacedAt());
        }
    }

    public record DeliveryOrderSummary(
            Long orderId,
            String orderNumber,
            String status,
            String customerName,
            String customerPhone,
            String street,
            String houseNumber,
            String apartmentNumber,
            String postalCode,
            String city,
            String paymentMethod,
            String paymentStatus,
            BigDecimal total,
            String customerNotes) {

        public static DeliveryOrderSummary from(KitchenOrder order) {
            return new DeliveryOrderSummary(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getStatus().name(),
                    order.getCustomerName(),
                    order.getCustomerPhone(),
                    order.getDeliveryStreet(),
                    order.getDeliveryHouseNumber(),
                    order.getDeliveryApartmentNumber(),
                    order.getDeliveryPostalCode(),
                    order.getDeliveryCity(),
                    order.getPaymentMethod(),
                    order.getPaymentStatus(),
                    order.getTotal(),
                    order.getCustomerNotes());
        }
    }

    public record DeliveryResponse(
            Long deliveryId,
            Long courierId,
            String courierName,
            int deliveryZoneCode,
            int estimatedRouteMinutes,
            boolean fallbackUsed,
            String status,
            Instant dispatchedAt,
            Instant completedAt,
            List<DeliveryOrderSummary> orders) {

        public static DeliveryResponse from(Delivery delivery, List<KitchenOrder> orders) {
            return new DeliveryResponse(
                    delivery.getId(),
                    delivery.getCourier().getId(),
                    delivery.getCourier().getFullName(),
                    delivery.getDeliveryZoneCode(),
                    delivery.getEstimatedRouteMinutes(),
                    delivery.isFallbackUsed(),
                    delivery.getStatus().name(),
                    delivery.getDispatchedAt(),
                    delivery.getCompletedAt(),
                    orders.stream().map(DeliveryOrderSummary::from).toList());
        }
    }
}
