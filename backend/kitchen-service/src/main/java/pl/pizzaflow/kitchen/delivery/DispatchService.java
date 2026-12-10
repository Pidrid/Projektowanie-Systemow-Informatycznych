package pl.pizzaflow.kitchen.delivery;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.config.KitchenSettings;
import pl.pizzaflow.kitchen.delivery.DeliveryDtos.CourierView;
import pl.pizzaflow.kitchen.delivery.DeliveryDtos.DeliveryResponse;
import pl.pizzaflow.kitchen.delivery.DeliveryDtos.ReadyOrderView;
import pl.pizzaflow.kitchen.integration.RouteTimeClient;
import pl.pizzaflow.kitchen.integration.RouteTimeClient.RouteTimeEstimate;
import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.KitchenOrderRepository;
import pl.pizzaflow.kitchen.order.OrderStatus;
import pl.pizzaflow.kitchen.order.OrderStatusTransitionService;

@Service
public class DispatchService {

    private final KitchenOrderRepository orderRepository;
    private final CourierRepository courierRepository;
    private final DeliveryRepository deliveryRepository;
    private final OrderStatusTransitionService transitionService;
    private final RouteTimeClient routeTimeClient;
    private final KitchenSettings kitchenSettings;

    public DispatchService(
            KitchenOrderRepository orderRepository,
            CourierRepository courierRepository,
            DeliveryRepository deliveryRepository,
            OrderStatusTransitionService transitionService,
            RouteTimeClient routeTimeClient,
            KitchenSettings kitchenSettings) {
        this.orderRepository = orderRepository;
        this.courierRepository = courierRepository;
        this.deliveryRepository = deliveryRepository;
        this.transitionService = transitionService;
        this.routeTimeClient = routeTimeClient;
        this.kitchenSettings = kitchenSettings;
    }

    @Transactional(readOnly = true)
    public List<ReadyOrderView> listReadyOrders() {
        return orderRepository.findByStatusOrderByPlacedAtAsc(OrderStatus.READY).stream()
                .map(ReadyOrderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CourierView> listCouriers() {
        return courierRepository.findAllByOrderByIdAsc().stream()
                .map(CourierView::from)
                .toList();
    }

    @Transactional
    public DeliveryResponse assignDelivery(Long courierId, List<Long> rawOrderIds) {
        List<Long> orderIds = rawOrderIds == null ? List.of() : rawOrderIds.stream().distinct().toList();
        if (orderIds.isEmpty() || orderIds.size() > kitchenSettings.maxOrdersPerDelivery()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A delivery must contain between 1 and " + kitchenSettings.maxOrdersPerDelivery() + " orders");
        }

        Courier courier = courierRepository.findByIdForUpdate(courierId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Courier not found"));
        if (!courier.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Courier is currently unavailable");
        }

        List<KitchenOrder> orders = orderRepository.findAllByIdInForUpdate(orderIds);
        if (orders.size() != orderIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more orders were not found");
        }

        for (KitchenOrder order : orders) {
            if (order.getStatus() != OrderStatus.READY) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Order " + order.getOrderNumber() + " is not READY for dispatch");
            }
        }

        int zoneCode = orders.getFirst().getDeliveryZoneCode();
        boolean sameZone = orders.stream().allMatch(order -> order.getDeliveryZoneCode() == zoneCode);
        if (!sameZone) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "All orders in a delivery must belong to the same delivery zone");
        }

        RouteTimeEstimate routeEstimate = routeTimeClient.estimateRouteMinutes(orders);

        Delivery delivery = new Delivery(
                courier,
                zoneCode,
                routeEstimate.routeMinutes(),
                routeEstimate.fallbackUsed(),
                DeliveryStatus.IN_PROGRESS,
                Instant.now());
        Delivery savedDelivery = deliveryRepository.save(delivery);

        courier.setAvailable(false);
        courierRepository.save(courier);

        for (KitchenOrder order : orders) {
            order.setDelivery(savedDelivery);
            order.setEstimatedDeliveryMinutes(routeEstimate.routeMinutes());
            transitionService.transitionOrder(order.getId(), OrderStatus.IN_DELIVERY);
        }

        List<KitchenOrder> updatedOrders = orderRepository.findByDeliveryIdOrderByIdAsc(savedDelivery.getId());
        return DeliveryResponse.from(savedDelivery, updatedOrders);
    }
}
