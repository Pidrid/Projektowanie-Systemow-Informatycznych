package pl.pizzaflow.client.menu;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PizzaPricingService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final MenuItemRepository menuItemRepository;
    private final AddonRepository addonRepository;
    private final PizzaPricingSettings pricingSettings;

    public PizzaPricingService(
            MenuItemRepository menuItemRepository,
            AddonRepository addonRepository,
            PizzaPricingSettings pricingSettings) {
        this.menuItemRepository = menuItemRepository;
        this.addonRepository = addonRepository;
        this.pricingSettings = pricingSettings;
    }

    @Cacheable(value = "menu", key = "'pizza:' + #request")
    public PizzaConfigurationResponse configure(ConfigurePizzaRequest request) {
        MenuItem item = menuItemRepository.findById(request.menuItemId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono dania"));
        if (item.getCategory() != MenuCategory.PIZZA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Konfigurację rozmiaru można zastosować tylko do pizzy");
        }
        if (!item.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Wybrane danie jest obecnie niedostępne");
        }

        List<Long> addonIds = request.addonIds() == null ? List.of() : request.addonIds();
        if (addonIds.size() > 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Do pizzy można dodać maksymalnie 4 dodatki");
        }
        if (new HashSet<>(addonIds).size() != addonIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ten sam dodatek nie może być wybrany więcej niż raz");
        }

        List<Addon> addons = addonRepository.findAllById(addonIds);
        if (addons.size() != addonIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono jednego z wybranych dodatków");
        }
        if (addons.stream().anyMatch(addon -> !addon.isAvailable())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Jeden z wybranych dodatków jest niedostępny");
        }

        BigDecimal unitPrice = item.getBasePrice()
                .add(requiredSurcharge(pricingSettings.sizeSurcharges(), request.size()))
                .add(requiredSurcharge(pricingSettings.doughSurcharges(), request.dough()))
                .add(addons.stream().map(Addon::getPrice).reduce(ZERO, BigDecimal::add))
                .setScale(2, RoundingMode.HALF_UP);

        if (unitPrice.signum() < 0) {
            throw new IllegalStateException("Configured pizza pricing produced a negative price");
        }

        return new PizzaConfigurationResponse(
                item.getId(),
                item.getName(),
                request.size(),
                request.dough(),
                addons.stream().map(AddonResponse::from).toList(),
                unitPrice);
    }

    private static <T> BigDecimal requiredSurcharge(Map<T, BigDecimal> surcharges, T selection) {
        BigDecimal surcharge = surcharges.get(selection);
        if (surcharge == null) {
            throw new IllegalStateException("Missing configured price for selection " + selection);
        }
        return surcharge;
    }

}
