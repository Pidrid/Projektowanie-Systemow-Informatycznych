package pl.pizzaflow.kitchen.order;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenOrderLine;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenOrderRequest;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenOrderResponse;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenQueueEstimate;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderHistoryItem;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderStatusResponse;
import pl.pizzaflow.kitchen.queue.KitchenQueueState;
import pl.pizzaflow.kitchen.queue.KitchenQueueStateRepository;
import pl.pizzaflow.kitchen.queue.KitchenTask;
import pl.pizzaflow.kitchen.queue.KitchenTaskRepository;
import pl.pizzaflow.kitchen.queue.KitchenTaskStatus;
import pl.pizzaflow.kitchen.queue.OvenLoadCalculator;
import pl.pizzaflow.kitchen.security.AccessGuard;

@Service
public class KitchenOrderService {

    private static final Set<KitchenTaskStatus> ACTIVE_TASK_STATUSES =
            EnumSet.of(KitchenTaskStatus.QUEUED, KitchenTaskStatus.PREPARING, KitchenTaskStatus.BAKING);

    private final KitchenOrderRepository orderRepository;
    private final KitchenQueueStateRepository queueStateRepository;
    private final KitchenTaskRepository taskRepository;
    private final OvenLoadCalculator ovenLoadCalculator;
    private final OrderStatusTransitionService transitionService;
    private final AccessGuard accessGuard;
    private final ApplicationEventPublisher eventPublisher;

    public KitchenOrderService(
            KitchenOrderRepository orderRepository,
            KitchenQueueStateRepository queueStateRepository,
            KitchenTaskRepository taskRepository,
            OvenLoadCalculator ovenLoadCalculator,
            OrderStatusTransitionService transitionService,
            AccessGuard accessGuard,
            ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.queueStateRepository = queueStateRepository;
        this.taskRepository = taskRepository;
        this.ovenLoadCalculator = ovenLoadCalculator;
        this.transitionService = transitionService;
        this.accessGuard = accessGuard;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public KitchenQueueEstimate getQueueEstimate(int pizzaCount) {
        if (pizzaCount < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "pizzaCount must not be negative");
        }
        KitchenQueueState queueState = queueStateRepository.findById(KitchenQueueState.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Kitchen queue state is not initialized"));
        int activeOnlinePizzas = taskRepository.sumPizzaCountByStatusIn(ACTIVE_TASK_STATUSES);
        int waitingMinutes = ovenLoadCalculator.calculateWaitingMinutes(queueState, activeOnlinePizzas, pizzaCount);
        return new KitchenQueueEstimate(waitingMinutes);
    }

    @Transactional
    public KitchenOrderResponse createOrder(KitchenOrderRequest request, Jwt jwt) {
        validateOrderCreationPrincipal(request, jwt);

        KitchenQueueState queueState = queueStateRepository.findByIdForUpdate(KitchenQueueState.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Kitchen queue state is not initialized"));

        int orderPizzaCount = request.items().stream()
                .filter(line -> "PIZZA".equalsIgnoreCase(line.category()))
                .mapToInt(KitchenOrderLine::quantity)
                .sum();
        int activeOnlinePizzas = taskRepository.sumPizzaCountByStatusIn(ACTIVE_TASK_STATUSES);
        int waitingMinutes = ovenLoadCalculator.calculateWaitingMinutes(queueState, activeOnlinePizzas, orderPizzaCount);
        int estimatedDeliveryMinutes = waitingMinutes + request.routeMinutes();

        String temporaryOrderNumber = "TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        String trackingToken = UUID.randomUUID().toString();

        KitchenOrder order = new KitchenOrder(
                temporaryOrderNumber,
                request.customerId(),
                request.customerName().trim(),
                normalize(request.customerEmail()),
                normalize(request.customerPhone()),
                request.deliveryAddress().street().trim(),
                request.deliveryAddress().houseNumber().trim(),
                normalize(request.deliveryAddress().apartmentNumber()),
                request.deliveryAddress().postalCode().trim(),
                request.deliveryAddress().city().trim(),
                request.deliveryAddress().latitude(),
                request.deliveryAddress().longitude(),
                request.deliveryZoneCode(),
                request.distanceKm(),
                request.routeMinutes(),
                estimatedDeliveryMinutes,
                request.paymentMethod().trim(),
                request.paymentStatus().trim(),
                request.subtotal(),
                request.discount(),
                request.deliveryFee(),
                request.total(),
                normalize(request.couponCode()),
                normalize(request.customerNotes()),
                OrderStatus.NEW,
                trackingToken);

        for (KitchenOrderLine line : request.items()) {
            String addonsDescription = line.addons() == null || line.addons().isEmpty()
                    ? null
                    : String.join(", ", line.addons());
            order.addItem(new KitchenOrderItem(
                    line.menuItemId(),
                    line.name().trim(),
                    line.category().trim(),
                    line.quantity(),
                    normalize(line.size()),
                    normalize(line.dough()),
                    addonsDescription,
                    line.unitPrice(),
                    line.lineTotal()));
        }

        KitchenOrder saved = orderRepository.saveAndFlush(order);
        saved.setOrderNumber("PZ-" + (200L + saved.getId()));
        saved = orderRepository.save(saved);

        int nextPosition = taskRepository.findMaxQueuePosition() + 1;
        KitchenTask task = new KitchenTask(
                saved,
                queueState,
                nextPosition,
                orderPizzaCount,
                waitingMinutes,
                KitchenTaskStatus.QUEUED);
        taskRepository.save(task);

        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                saved.getId(),
                saved.getOrderNumber(),
                saved.getStatus(),
                Instant.now(),
                saved.getEstimatedDeliveryMinutes(),
                waitingMinutes));

        return new KitchenOrderResponse(
                saved.getId(),
                saved.getOrderNumber(),
                saved.getStatus().name(),
                saved.getEstimatedDeliveryMinutes(),
                saved.getTrackingToken());
    }

    @Transactional(readOnly = true)
    public List<OrderHistoryItem> getCustomerOrders(Long customerId, Jwt jwt) {
        Long resolvedCustomerId = resolveAuthorizedCustomerId(customerId, jwt);
        return orderRepository.findByCustomerIdOrderByPlacedAtDesc(resolvedCustomerId).stream()
                .map(OrderHistoryItem::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderStatusResponse getOrderStatus(String orderNumber, Jwt jwt, String trackingToken) {
        KitchenOrder order = findByOrderNumber(orderNumber);
        accessGuard.assertCanAccessOrder(order, jwt, trackingToken);
        return OrderStatusResponse.from(order);
    }

    @Transactional
    public OrderStatusResponse cancelOrder(String orderNumber, Jwt jwt, String trackingToken) {
        KitchenOrder order = findByOrderNumber(orderNumber);
        accessGuard.assertCanAccessOrder(order, jwt, trackingToken);
        if (jwt != null && "COURIER".equals(jwt.getClaimAsString("role"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Couriers cannot cancel orders");
        }
        KitchenOrder cancelled = transitionService.transitionOrder(order.getId(), OrderStatus.CANCELLED);
        return OrderStatusResponse.from(cancelled);
    }

    public KitchenOrder findByOrderNumber(String rawOrderNumber) {
        String normalized = normalizeOrderNumber(rawOrderNumber);
        return orderRepository.findByOrderNumberIgnoreCase(normalized)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private void validateOrderCreationPrincipal(KitchenOrderRequest request, Jwt jwt) {
        if (accessGuard.isServiceToken(jwt)) {
            return;
        }
        if (jwt != null && "CUSTOMER".equals(jwt.getClaimAsString("role"))) {
            Long subjectId = accessGuard.requireCustomerSubject(jwt);
            if (request.customerId() == null || !request.customerId().equals(subjectId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Customer order must match authenticated subject");
            }
            return;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Order submission requires CUSTOMER or CLIENT_SERVICE role");
    }

    private Long resolveAuthorizedCustomerId(Long customerId, Jwt jwt) {
        if (accessGuard.isServiceToken(jwt)) {
            if (customerId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "customerId query parameter is required");
            }
            return customerId;
        }
        if (jwt != null && "CUSTOMER".equals(jwt.getClaimAsString("role"))) {
            Long subjectId = accessGuard.requireCustomerSubject(jwt);
            if (customerId != null && !customerId.equals(subjectId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Customers can only view their own orders");
            }
            return subjectId;
        }
        if (accessGuard.isStaff(jwt)) {
            if (customerId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "customerId query parameter is required");
            }
            return customerId;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    private static String normalizeOrderNumber(String rawOrderNumber) {
        if (rawOrderNumber == null) {
            return "";
        }
        String trimmed = rawOrderNumber.trim();
        return trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
