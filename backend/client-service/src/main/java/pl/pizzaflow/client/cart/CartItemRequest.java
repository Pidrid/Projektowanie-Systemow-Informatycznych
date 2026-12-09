package pl.pizzaflow.client.cart;

import java.util.List;

import pl.pizzaflow.client.menu.DoughThickness;
import pl.pizzaflow.client.menu.PizzaSize;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CartItemRequest(
        @NotNull Long menuItemId,
        @Positive int quantity,
        PizzaSize size,
        DoughThickness dough,
        List<Long> addonIds) {
}
