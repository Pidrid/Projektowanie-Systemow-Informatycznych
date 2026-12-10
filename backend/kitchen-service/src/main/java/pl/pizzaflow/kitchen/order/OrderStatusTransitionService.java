package pl.pizzaflow.kitchen.order;

import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.queue.KitchenQueueState;
import pl.pizzaflow.kitchen.queue.KitchenQueueStateRepository;
import pl.pizzaflow.kitchen.queue.KitchenTask;
import pl.pizzaflow.kitchen.queue.KitchenTaskRepository;
import pl.pizzaflow.kitchen.queue.KitchenTaskStatus;
import pl.pizzaflow.kitchen.queue.OvenLoadCalculator;

@Service
public class OrderStatusTransitionService {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = buildTransitions();
    private static final Set<KitchenTaskStatus> ACTIVE_TASK_STATUSES =
            EnumSet.of(KitchenTaskStatus.QUEUED, KitchenTaskStatus.PREPARING, KitchenTaskStatus.BAKING);

    private final KitchenOrderRepository orderRepository;
    private final KitchenTaskRepository taskRepository;
    private final KitchenQueueStateRepository queueStateRepository;
    private final OvenLoadCalculator ovenLoadCalculator;
    private final ApplicationEventPublisher eventPublisher;

    public OrderStatusTransitionService(
            KitchenOrderRepository orderRepository,
            KitchenTaskRepository taskRepository,
            KitchenQueueStateRepository queueStateRepository,
            OvenLoadCalculator ovenLoadCalculator,
            ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.taskRepository = taskRepository;
        this.queueStateRepository = queueStateRepository;
        this.ovenLoadCalculator = ovenLoadCalculator;
        this.eventPublisher = eventPublisher;
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildTransitions() {
        Map<OrderStatus, Set<OrderStatus>> map = new EnumMap<>(OrderStatus.class);
        map.put(OrderStatus.NEW, EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED));
        map.put(OrderStatus.ACCEPTED, EnumSet.of(OrderStatus.PREPARING, OrderStatus.CANCELLED));
        map.put(OrderStatus.PREPARING, EnumSet.of(OrderStatus.BAKING));
        map.put(OrderStatus.BAKING, EnumSet.of(OrderStatus.READY));
        map.put(OrderStatus.READY, EnumSet.of(OrderStatus.IN_DELIVERY));
        map.put(OrderStatus.IN_DELIVERY, EnumSet.of(OrderStatus.DELIVERED));
        map.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class));
        map.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        return map;
    }

    public boolean isTransitionAllowed(OrderStatus current, OrderStatus target) {
        if (current == null || target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target);
    }

    @Transactional
    public KitchenOrder transitionOrder(Long orderId, OrderStatus targetStatus) {
        KitchenQueueState queueState = queueStateRepository.findByIdForUpdate(KitchenQueueState.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Kitchen queue state is not initialized"));
        KitchenOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        OrderStatus currentStatus = order.getStatus();
        if (!isTransitionAllowed(currentStatus, targetStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Illegal order status transition from " + currentStatus + " to " + targetStatus);
        }

        order.setStatus(targetStatus);
        KitchenTask task = taskRepository.findByOrderId(order.getId()).orElse(null);
        int taskWaitingMinutes = task != null ? task.getEstimatedKitchenMinutes() : 0;

        if (task != null) {
            Instant now = Instant.now();
            switch (targetStatus) {
                case PREPARING -> {
                    task.setStatus(KitchenTaskStatus.PREPARING);
                    if (task.getStartedAt() == null) {
                        task.setStartedAt(now);
                    }
                }
                case BAKING -> {
                    task.setStatus(KitchenTaskStatus.BAKING);
                    if (task.getStartedAt() == null) {
                        task.setStartedAt(now);
                    }
                }
                case READY -> {
                    task.setStatus(KitchenTaskStatus.COMPLETED);
                    task.setCompletedAt(now);
                    task.setEstimatedKitchenMinutes(0);
                    order.setEstimatedDeliveryMinutes(order.getRouteMinutes());
                    taskWaitingMinutes = 0;
                }
                case CANCELLED -> {
                    task.setStatus(KitchenTaskStatus.CANCELLED);
                    task.setCompletedAt(now);
                    task.setEstimatedKitchenMinutes(0);
                    order.setEstimatedDeliveryMinutes(0);
                    taskWaitingMinutes = 0;
                }
                case IN_DELIVERY, DELIVERED, NEW, ACCEPTED -> {
                    // No kitchen task status change beyond initial QUEUED
                }
            }
            taskRepository.save(task);
        }

        if (targetStatus == OrderStatus.READY || targetStatus == OrderStatus.CANCELLED) {
            recalculateActiveQueueEtas(queueState);
        }

        KitchenOrder saved = orderRepository.save(order);
        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                saved.getId(),
                saved.getOrderNumber(),
                saved.getStatus(),
                Instant.now(),
                saved.getEstimatedDeliveryMinutes(),
                taskWaitingMinutes));
        return saved;
    }

    @Transactional
    public void recalculateActiveQueueEtas(KitchenQueueState queueState) {
        List<KitchenTask> activeTasks = taskRepository.findByStatusInOrderByQueuePositionAsc(ACTIVE_TASK_STATUSES);
        int cumulativePizzas = 0;
        for (KitchenTask activeTask : activeTasks) {
            cumulativePizzas += activeTask.getPizzaCount();
            int waitingMinutes = ovenLoadCalculator.calculateWaitingMinutes(
                    cumulativePizzas,
                    queueState.getDineInPizzaCount(),
                    0,
                    queueState.getOvenCapacity(),
                    queueState.getBakeCycleMinutes(),
                    queueState.getPackingMinutes());
            activeTask.setEstimatedKitchenMinutes(waitingMinutes);
            KitchenOrder activeOrder = activeTask.getOrder();
            activeOrder.setEstimatedDeliveryMinutes(waitingMinutes + activeOrder.getRouteMinutes());
        }
    }
}
