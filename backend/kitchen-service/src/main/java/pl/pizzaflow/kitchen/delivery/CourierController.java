package pl.pizzaflow.kitchen.delivery;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pl.pizzaflow.kitchen.delivery.DeliveryDtos.DeliveryResponse;

@RestController
@RequestMapping("/api/kitchen/courier")
public class CourierController {

    private final CourierService courierService;

    public CourierController(CourierService courierService) {
        this.courierService = courierService;
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasRole('COURIER')")
    public List<DeliveryResponse> listAssignedDeliveries(@AuthenticationPrincipal Jwt jwt) {
        return courierService.listAssignedDeliveries(jwt);
    }

    @PatchMapping("/deliveries/{deliveryId}/orders/{orderId}/deliver")
    @PreAuthorize("hasRole('COURIER')")
    public DeliveryResponse markOrderDelivered(
            @PathVariable Long deliveryId,
            @PathVariable Long orderId,
            @AuthenticationPrincipal Jwt jwt) {
        return courierService.markOrderDelivered(deliveryId, orderId, jwt);
    }
}
