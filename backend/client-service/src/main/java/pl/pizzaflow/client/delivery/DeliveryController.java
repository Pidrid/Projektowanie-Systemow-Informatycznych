package pl.pizzaflow.client.delivery;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/delivery")
public class DeliveryController {

    private final DeliveryEstimateService deliveryEstimateService;

    public DeliveryController(DeliveryEstimateService deliveryEstimateService) {
        this.deliveryEstimateService = deliveryEstimateService;
    }

    @PostMapping("/estimate")
    public DeliveryEstimateResponse estimate(@Valid @RequestBody DeliveryEstimateRequest request) {
        return deliveryEstimateService.estimate(request);
    }
}
