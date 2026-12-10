package pl.pizzaflow.kitchen.queue;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.kitchen.ingredient.IngredientAvailability;
import pl.pizzaflow.kitchen.ingredient.IngredientAvailabilityRepository;
import pl.pizzaflow.kitchen.integration.ClientMenuSyncClient;
import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderStatusResponse;
import pl.pizzaflow.kitchen.order.KitchenOrderItem;
import pl.pizzaflow.kitchen.order.OrderStatus;
import pl.pizzaflow.kitchen.order.OrderStatusTransitionService;

@Service
public class CookPanelService {

    private static final Set<KitchenTaskStatus> ACTIVE_TASK_STATUSES =
            EnumSet.of(KitchenTaskStatus.QUEUED, KitchenTaskStatus.PREPARING, KitchenTaskStatus.BAKING);

    private final KitchenQueueStateRepository queueStateRepository;
    private final KitchenTaskRepository taskRepository;
    private final OvenLoadCalculator ovenLoadCalculator;
    private final OrderStatusTransitionService transitionService;
    private final IngredientAvailabilityRepository ingredientRepository;
    private final ClientMenuSyncClient clientMenuSyncClient;

    public CookPanelService(
            KitchenQueueStateRepository queueStateRepository,
            KitchenTaskRepository taskRepository,
            OvenLoadCalculator ovenLoadCalculator,
            OrderStatusTransitionService transitionService,
            IngredientAvailabilityRepository ingredientRepository,
            ClientMenuSyncClient clientMenuSyncClient) {
        this.queueStateRepository = queueStateRepository;
        this.taskRepository = taskRepository;
        this.ovenLoadCalculator = ovenLoadCalculator;
        this.transitionService = transitionService;
        this.ingredientRepository = ingredientRepository;
        this.clientMenuSyncClient = clientMenuSyncClient;
    }

    @Transactional(readOnly = true)
    public KitchenQueueSnapshot getQueueSnapshot() {
        KitchenQueueState queueState = queueStateRepository.findById(KitchenQueueState.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Kitchen queue state is not initialized"));
        List<KitchenTask> activeTasks = taskRepository.findByStatusInOrderByQueuePositionAsc(ACTIVE_TASK_STATUSES);
        int activeOnlinePizzas = activeTasks.stream().mapToInt(KitchenTask::getPizzaCount).sum();
        int nextWaitingMinutes = ovenLoadCalculator.calculateWaitingMinutes(queueState, activeOnlinePizzas, 0);

        List<KitchenTaskView> taskViews = activeTasks.stream()
                .map(CookPanelService::toTaskView)
                .toList();

        return new KitchenQueueSnapshot(
                queueState.getOvenCapacity(),
                queueState.getBakeCycleMinutes(),
                queueState.getPackingMinutes(),
                queueState.getDineInPizzaCount(),
                activeOnlinePizzas,
                nextWaitingMinutes,
                taskViews);
    }

    @Transactional
    public KitchenQueueSnapshot updateDineInPizzaCount(int dineInPizzaCount) {
        if (dineInPizzaCount < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dineInPizzaCount must not be negative");
        }
        KitchenQueueState queueState = queueStateRepository.findByIdForUpdate(KitchenQueueState.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Kitchen queue state is not initialized"));
        queueState.setDineInPizzaCount(dineInPizzaCount);
        queueStateRepository.save(queueState);
        transitionService.recalculateActiveQueueEtas(queueState);
        return getQueueSnapshot();
    }

    @Transactional
    public OrderStatusResponse updateKitchenOrderStatus(Long orderId, OrderStatus targetStatus) {
        if (targetStatus != OrderStatus.ACCEPTED
                && targetStatus != OrderStatus.PREPARING
                && targetStatus != OrderStatus.BAKING
                && targetStatus != OrderStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cook can only transition orders to ACCEPTED, PREPARING, BAKING, or READY");
        }
        KitchenOrder updated = transitionService.transitionOrder(orderId, targetStatus);
        return OrderStatusResponse.from(updated);
    }

    @Transactional(readOnly = true)
    public List<IngredientView> listIngredients() {
        return ingredientRepository.findAllByOrderByIdAsc().stream()
                .map(IngredientView::from)
                .toList();
    }

    @Transactional
    public IngredientAvailabilityResult updateIngredientAvailability(
            Long ingredientId, boolean available, String bearerToken) {
        IngredientAvailability ingredient = ingredientRepository.findById(ingredientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingredient not found"));
        ingredient.setAvailable(available);
        IngredientAvailability saved = ingredientRepository.save(ingredient);
        boolean synced = clientMenuSyncClient.syncAddonAvailability(
                saved.getClientAddonId(), available, bearerToken);
        return new IngredientAvailabilityResult(
                saved.getId(), saved.getName(), saved.getClientAddonId(), saved.isAvailable(), synced);
    }

    private static KitchenTaskView toTaskView(KitchenTask task) {
        KitchenOrder order = task.getOrder();
        List<TaskItemView> items = order.getItems().stream()
                .map(CookPanelService::toItemView)
                .toList();
        return new KitchenTaskView(
                task.getId(),
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                task.getStatus().name(),
                task.getQueuePosition(),
                task.getPizzaCount(),
                task.getEstimatedKitchenMinutes(),
                order.getPlacedAt(),
                order.getDeliveryZoneCode(),
                order.getCustomerNotes(),
                items);
    }

    private static TaskItemView toItemView(KitchenOrderItem item) {
        return new TaskItemView(
                item.getMenuItemId(),
                item.getItemName(),
                item.getCategory(),
                item.getQuantity(),
                item.getSize(),
                item.getDough(),
                item.getAddonsDescription());
    }

    public record KitchenQueueSnapshot(
            int ovenCapacity,
            int bakeCycleMinutes,
            int packingMinutes,
            int dineInPizzaCount,
            int activeOnlinePizzaCount,
            int estimatedNextOrderWaitingMinutes,
            List<KitchenTaskView> tasks) {
    }

    public record KitchenTaskView(
            Long taskId,
            Long orderId,
            String orderNumber,
            String orderStatus,
            String taskStatus,
            int queuePosition,
            int pizzaCount,
            int estimatedKitchenMinutes,
            Instant placedAt,
            int deliveryZoneCode,
            String customerNotes,
            List<TaskItemView> items) {
    }

    public record TaskItemView(
            Long menuItemId,
            String name,
            String category,
            int quantity,
            String size,
            String dough,
            String addonsDescription) {
    }

    public record IngredientView(Long id, String name, Long clientAddonId, boolean available) {
        public static IngredientView from(IngredientAvailability entity) {
            return new IngredientView(entity.getId(), entity.getName(), entity.getClientAddonId(), entity.isAvailable());
        }
    }

    public record IngredientAvailabilityResult(
            Long id,
            String name,
            Long clientAddonId,
            boolean available,
            boolean clientMenuSynced) {
    }
}
