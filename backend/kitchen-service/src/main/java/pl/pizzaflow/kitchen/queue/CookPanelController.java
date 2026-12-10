package pl.pizzaflow.kitchen.queue;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pl.pizzaflow.kitchen.order.KitchenOrderDtos.OrderStatusResponse;
import pl.pizzaflow.kitchen.order.OrderStatus;
import pl.pizzaflow.kitchen.queue.CookPanelService.IngredientAvailabilityResult;
import pl.pizzaflow.kitchen.queue.CookPanelService.IngredientView;
import pl.pizzaflow.kitchen.queue.CookPanelService.KitchenQueueSnapshot;

@RestController
@RequestMapping("/api/kitchen")
public class CookPanelController {

    private final CookPanelService cookPanelService;

    public CookPanelController(CookPanelService cookPanelService) {
        this.cookPanelService = cookPanelService;
    }

    @GetMapping("/cook/queue")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public KitchenQueueSnapshot getQueue() {
        return cookPanelService.getQueueSnapshot();
    }

    @PatchMapping("/cook/queue/dine-in")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public KitchenQueueSnapshot updateDineInCount(@Valid @RequestBody DineInCountRequest request) {
        return cookPanelService.updateDineInPizzaCount(request.dineInPizzaCount());
    }

    @PatchMapping("/cook/orders/{orderId}/status")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public OrderStatusResponse updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return cookPanelService.updateKitchenOrderStatus(orderId, request.status());
    }

    @GetMapping("/ingredients")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public List<IngredientView> listIngredients() {
        return cookPanelService.listIngredients();
    }

    @PatchMapping("/ingredients/{id}/availability")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public IngredientAvailabilityResult updateIngredientAvailability(
            @PathVariable Long id,
            @Valid @RequestBody AvailabilityRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String token = jwt == null ? null : jwt.getTokenValue();
        return cookPanelService.updateIngredientAvailability(id, request.available(), token);
    }

    public record DineInCountRequest(@NotNull @Min(0) Integer dineInPizzaCount) {
    }

    public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {
    }

    public record AvailabilityRequest(@NotNull Boolean available) {
    }
}
