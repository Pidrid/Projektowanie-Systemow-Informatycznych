package pl.pizzaflow.client.menu;

import java.math.BigDecimal;
import java.util.List;

public record PizzaConfigurationResponse(
        Long menuItemId,
        String name,
        PizzaSize size,
        DoughThickness dough,
        List<AddonResponse> addons,
        BigDecimal unitPrice) {
}
