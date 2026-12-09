package pl.pizzaflow.client.cart;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

public record CartValidationRequest(
        @NotEmpty List<@Valid CartItemRequest> items,
        String couponCode,
        Integer deliveryZoneCode) {
}
