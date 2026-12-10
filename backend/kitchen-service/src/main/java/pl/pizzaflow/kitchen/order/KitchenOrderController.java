package pl.pizzaflow.kitchen.order;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenOrderRequest;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenOrderResponse;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.KitchenQueueEstimate;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderHistoryItem;
import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderStatusResponse;

@RestController
@RequestMapping("/api/kitchen")
public class KitchenOrderController {

    private final KitchenOrderService orderService;

    public KitchenOrderController(KitchenOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/queue/estimate")
    public KitchenQueueEstimate getQueueEstimate(@RequestParam(defaultValue = "0") int pizzaCount) {
        return orderService.getQueueEstimate(pizzaCount);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public KitchenOrderResponse createOrder(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody KitchenOrderRequest request) {
        return orderService.createOrder(request, jwt);
    }

    @GetMapping("/orders")
    public List<OrderHistoryItem> getCustomerOrders(
            @RequestParam(required = false) Long customerId,
            @AuthenticationPrincipal Jwt jwt) {
        return orderService.getCustomerOrders(customerId, jwt);
    }

    @GetMapping("/orders/{orderNumber}")
    public OrderStatusResponse getOrderStatus(
            @PathVariable String orderNumber,
            @RequestParam(required = false) String trackingToken,
            @AuthenticationPrincipal Jwt jwt) {
        return orderService.getOrderStatus(orderNumber, jwt, trackingToken);
    }

    @PostMapping("/orders/{orderNumber}/cancel")
    public OrderStatusResponse cancelOrder(
            @PathVariable String orderNumber,
            @RequestParam(required = false) String trackingToken,
            @AuthenticationPrincipal Jwt jwt) {
        return orderService.cancelOrder(orderNumber, jwt, trackingToken);
    }
}
