package pl.pizzaflow.kitchen.sse;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.KitchenOrderService;
import pl.pizzaflow.kitchen.queue.KitchenTask;
import pl.pizzaflow.kitchen.queue.KitchenTaskRepository;
import pl.pizzaflow.kitchen.security.AccessGuard;

@RestController
@RequestMapping("/api/kitchen/orders")
public class OrderSseController {

    private final KitchenOrderService orderService;
    private final KitchenTaskRepository taskRepository;
    private final AccessGuard accessGuard;
    private final OrderSseService sseService;

    public OrderSseController(
            KitchenOrderService orderService,
            KitchenTaskRepository taskRepository,
            AccessGuard accessGuard,
            OrderSseService sseService) {
        this.orderService = orderService;
        this.taskRepository = taskRepository;
        this.accessGuard = accessGuard;
        this.sseService = sseService;
    }

    @GetMapping(value = "/{orderNumber}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamOrderEvents(
            @PathVariable String orderNumber,
            @RequestParam(required = false) String trackingToken,
            @AuthenticationPrincipal Jwt jwt) {
        KitchenOrder order = orderService.findByOrderNumber(orderNumber);
        accessGuard.assertCanAccessOrder(order, jwt, trackingToken);
        int waitingMinutes = taskRepository.findByOrderId(order.getId())
                .map(KitchenTask::getEstimatedKitchenMinutes)
                .orElse(0);
        return sseService.subscribe(order, waitingMinutes);
    }
}
