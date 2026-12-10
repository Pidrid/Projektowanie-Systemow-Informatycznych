package pl.pizzaflow.kitchen.delivery;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pl.pizzaflow.kitchen.delivery.DeliveryDtos.CourierView;
import pl.pizzaflow.kitchen.delivery.DeliveryDtos.DeliveryResponse;
import pl.pizzaflow.kitchen.delivery.DeliveryDtos.ReadyOrderView;

@RestController
@RequestMapping("/api/kitchen/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;

    public DispatchController(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @GetMapping("/ready-orders")
    @PreAuthorize("hasRole('DISPATCHER')")
    public List<ReadyOrderView> listReadyOrders() {
        return dispatchService.listReadyOrders();
    }

    @GetMapping("/couriers")
    @PreAuthorize("hasRole('DISPATCHER')")
    public List<CourierView> listCouriers() {
        return dispatchService.listCouriers();
    }

    @PostMapping("/deliveries")
    @PreAuthorize("hasRole('DISPATCHER')")
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryResponse assignDelivery(@Valid @RequestBody AssignDeliveryRequest request) {
        return dispatchService.assignDelivery(request.courierId(), request.orderIds());
    }

    public record AssignDeliveryRequest(
            @NotNull Long courierId,
            @NotEmpty List<@NotNull Long> orderIds) {
    }
}
