package pl.pizzaflow.kitchen.delivery;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.delivery.DeliveryDtos.DeliveryResponse;
import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.KitchenOrderRepository;
import pl.pizzaflow.kitchen.order.OrderStatus;
import pl.pizzaflow.kitchen.order.OrderStatusTransitionService;
import pl.pizzaflow.kitchen.security.AccessGuard;

@Service
public class CourierService {

    private final CourierRepository courierRepository;
    private final DeliveryRepository deliveryRepository;
    private final KitchenOrderRepository orderRepository;
    private final OrderStatusTransitionService transitionService;
    private final AccessGuard accessGuard;

    public CourierService(
            CourierRepository courierRepository,
            DeliveryRepository deliveryRepository,
            KitchenOrderRepository orderRepository,
            OrderStatusTransitionService transitionService,
            AccessGuard accessGuard) {
        this.courierRepository = courierRepository;
        this.deliveryRepository = deliveryRepository;
        this.orderRepository = orderRepository;
        this.transitionService = transitionService;
        this.accessGuard = accessGuard;
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> listAssignedDeliveries(Jwt jwt) {
        Courier courier = resolveCourier(jwt);
        return deliveryRepository.findByCourierIdAndStatusOrderByDispatchedAtDesc(
                        courier.getId(), DeliveryStatus.IN_PROGRESS)
                .stream()
                .map(delivery -> DeliveryResponse.from(
                        delivery, orderRepository.findByDeliveryIdOrderByIdAsc(delivery.getId())))
                .toList();
    }

    @Transactional
    public DeliveryResponse markOrderDelivered(Long deliveryId, Long orderId, Jwt jwt) {
        Courier courier = resolveCourier(jwt);
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery not found"));

        if (!delivery.getCourier().getId().equals(courier.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You are not assigned to this delivery");
        }
        if (delivery.getStatus() == DeliveryStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Delivery is already completed");
        }

        KitchenOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getDelivery() == null || !order.getDelivery().getId().equals(deliveryId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Order does not belong to this delivery");
        }

        transitionService.transitionOrder(orderId, OrderStatus.DELIVERED);

        List<KitchenOrder> deliveryOrders = orderRepository.findByDeliveryIdOrderByIdAsc(deliveryId);
        boolean allDelivered = deliveryOrders.stream()
                .allMatch(item -> item.getStatus() == OrderStatus.DELIVERED);
        if (allDelivered) {
            delivery.setStatus(DeliveryStatus.COMPLETED);
            delivery.setCompletedAt(Instant.now());
            deliveryRepository.save(delivery);

            Courier lockedCourier = courierRepository.findByIdForUpdate(courier.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Courier not found"));
            lockedCourier.setAvailable(true);
            courierRepository.save(lockedCourier);
        }

        return DeliveryResponse.from(delivery, deliveryOrders);
    }

    private Courier resolveCourier(Jwt jwt) {
        Long userId = accessGuard.requireStaffSubject(jwt);
        return courierRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Courier profile not found for user"));
    }
}
