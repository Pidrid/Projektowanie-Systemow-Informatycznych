package pl.pizzaflow.client.menu;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MenuCatalogService {

    private final MenuItemRepository menuItemRepository;
    private final AddonRepository addonRepository;
    private final PizzaPricingService pizzaPricingService;

    public MenuCatalogService(
            MenuItemRepository menuItemRepository,
            AddonRepository addonRepository,
            PizzaPricingService pizzaPricingService) {
        this.menuItemRepository = menuItemRepository;
        this.addonRepository = addonRepository;
        this.pizzaPricingService = pizzaPricingService;
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "menu", key = "#category + ':' + #available")
    public MenuResponse getMenu(MenuCategory category, Boolean available) {
        List<MenuItemResponse> items = menuItemRepository.findAll().stream()
                .filter(item -> category == null || item.getCategory() == category)
                .filter(item -> available == null || item.isAvailable() == available)
                .map(MenuItemResponse::from)
                .toList();

        List<AddonResponse> addons = addonRepository.findAll().stream()
                .filter(addon -> available == null || addon.isAvailable() == available)
                .map(AddonResponse::from)
                .toList();

        return new MenuResponse(items, addons);
    }

    @Transactional(readOnly = true)
    public PizzaConfigurationResponse configurePizza(ConfigurePizzaRequest request) {
        return pizzaPricingService.configure(request);
    }

    @Transactional
    @CacheEvict(value = "menu", allEntries = true)
    public MenuItem updateMenuItemAvailability(Long id, boolean available) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono dania"));
        item.setAvailable(available);
        return item;
    }

    @Transactional
    @CacheEvict(value = "menu", allEntries = true)
    public Addon updateAddonAvailability(Long id, boolean available) {
        Addon addon = addonRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono dodatku"));
        addon.setAvailable(available);
        return addon;
    }

    @CacheEvict(value = "menu", allEntries = true)
    public void refreshMenuCache() {
    }
}
