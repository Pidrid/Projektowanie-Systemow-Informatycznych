package pl.pizzaflow.client.menu;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/menu")
public class MenuController {

    private final MenuCatalogService menuCatalogService;

    public MenuController(MenuCatalogService menuCatalogService) {
        this.menuCatalogService = menuCatalogService;
    }

    @GetMapping
    public MenuResponse getMenu(
            @RequestParam(required = false) MenuCategory category,
            @RequestParam(required = false, defaultValue = "true") Boolean available) {
        return menuCatalogService.getMenu(category, available);
    }

    @PostMapping("/configurations")
    public PizzaConfigurationResponse configurePizza(@Valid @RequestBody ConfigurePizzaRequest request) {
        return menuCatalogService.configurePizza(request);
    }

    @PatchMapping("/{id}/availability")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public MenuItemResponse updateMenuItemAvailability(
            @PathVariable Long id,
            @Valid @RequestBody AvailabilityRequest request) {
        return MenuItemResponse.from(menuCatalogService.updateMenuItemAvailability(id, request.available()));
    }

    @PatchMapping("/addons/{id}/availability")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    public AddonResponse updateAddonAvailability(
            @PathVariable Long id,
            @Valid @RequestBody AvailabilityRequest request) {
        return AddonResponse.from(menuCatalogService.updateAddonAvailability(id, request.available()));
    }

    @PostMapping("/cache/refresh")
    @PreAuthorize("hasAnyRole('COOK', 'DISPATCHER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refreshMenuCache() {
        menuCatalogService.refreshMenuCache();
    }
}
