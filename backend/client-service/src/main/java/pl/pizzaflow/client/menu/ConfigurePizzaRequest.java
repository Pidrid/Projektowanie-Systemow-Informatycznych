package pl.pizzaflow.client.menu;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public record ConfigurePizzaRequest(
        @NotNull Long menuItemId,
        @NotNull PizzaSize size,
        @NotNull DoughThickness dough,
        List<Long> addonIds) {
}
