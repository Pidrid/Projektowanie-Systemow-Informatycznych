package pl.pizzaflow.client.order;

import java.util.List;

import pl.pizzaflow.client.cart.CartItemRequest;
import pl.pizzaflow.client.user.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(
        @NotEmpty List<@Valid CartItemRequest> items,
        String couponCode,
        @NotNull @Valid AddressRequest deliveryAddress,
        @NotNull PaymentMethod paymentMethod,
        @Size(max = 120) String customerName,
        @Size(max = 24) String customerPhone,
        @Size(max = 254) String customerEmail,
        @Size(max = 500) String customerNotes) {
}
