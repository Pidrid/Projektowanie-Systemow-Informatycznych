package pl.pizzaflow.client.menu;

import java.math.BigDecimal;

public record MenuItemResponse(
        Long id,
        String name,
        MenuCategory category,
        String ingredients,
        BigDecimal basePrice,
        boolean available) {

    public static MenuItemResponse from(MenuItem item) {
        return new MenuItemResponse(
                item.getId(),
                item.getName(),
                item.getCategory(),
                item.getIngredients(),
                item.getBasePrice(),
                item.isAvailable());
    }
}
