package pl.pizzaflow.client.menu;

import java.util.List;

public record MenuResponse(List<MenuItemResponse> items, List<AddonResponse> addons) {
}
