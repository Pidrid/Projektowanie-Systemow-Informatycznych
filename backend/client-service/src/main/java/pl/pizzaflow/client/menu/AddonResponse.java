package pl.pizzaflow.client.menu;

import java.math.BigDecimal;

public record AddonResponse(Long id, String name, BigDecimal price, boolean available) {

    public static AddonResponse from(Addon addon) {
        return new AddonResponse(addon.getId(), addon.getName(), addon.getPrice(), addon.isAvailable());
    }
}
