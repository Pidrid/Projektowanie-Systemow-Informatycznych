package pl.pizzaflow.client.cart;

import java.math.BigDecimal;
import java.util.List;

import pl.pizzaflow.client.menu.AddonResponse;
import pl.pizzaflow.client.menu.DoughThickness;
import pl.pizzaflow.client.menu.MenuCategory;
import pl.pizzaflow.client.menu.PizzaSize;

public record CartLineResponse(
        Long menuItemId,
        String name,
        MenuCategory category,
        int quantity,
        PizzaSize size,
        DoughThickness dough,
        List<AddonResponse> addons,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {
}
