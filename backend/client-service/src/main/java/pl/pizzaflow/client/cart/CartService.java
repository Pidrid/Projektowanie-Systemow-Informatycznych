package pl.pizzaflow.client.cart;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.client.delivery.DeliveryZone;
import pl.pizzaflow.client.menu.AddonResponse;
import pl.pizzaflow.client.menu.Coupon;
import pl.pizzaflow.client.menu.CouponRepository;
import pl.pizzaflow.client.menu.DoughThickness;
import pl.pizzaflow.client.menu.MenuCategory;
import pl.pizzaflow.client.menu.MenuItem;
import pl.pizzaflow.client.menu.MenuItemRepository;
import pl.pizzaflow.client.menu.PizzaConfigurationResponse;
import pl.pizzaflow.client.menu.PizzaPricingService;
import pl.pizzaflow.client.menu.PizzaSize;

@Service
public class CartService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final int MAX_QUANTITY_PER_ITEM = 50;

    private final MenuItemRepository menuItemRepository;
    private final CouponRepository couponRepository;
    private final PizzaPricingService pizzaPricingService;

    public CartService(
            MenuItemRepository menuItemRepository,
            CouponRepository couponRepository,
            PizzaPricingService pizzaPricingService) {
        this.menuItemRepository = menuItemRepository;
        this.couponRepository = couponRepository;
        this.pizzaPricingService = pizzaPricingService;
    }

    @Transactional(readOnly = true)
    public CartSummary validate(CartValidationRequest request) {
        List<CartLineResponse> lines = new ArrayList<>();
        BigDecimal subtotal = ZERO;

        for (CartItemRequest cartItem : request.items()) {
            if (cartItem.quantity() > MAX_QUANTITY_PER_ITEM) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Liczba sztuk jednej pozycji nie może przekraczać 50");
            }
            MenuItem menuItem = menuItemRepository.findById(cartItem.menuItemId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono dania"));
            if (!menuItem.isAvailable()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Jedno z wybranych dań jest niedostępne");
            }

            BigDecimal unitPrice;
            List<AddonResponse> addons;
            PizzaSize size = cartItem.size();
            DoughThickness dough = cartItem.dough();
            if (menuItem.getCategory() == MenuCategory.PIZZA) {
                if (size == null || dough == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wybierz rozmiar i grubość ciasta pizzy");
                }
                PizzaConfigurationResponse configuration = pizzaPricingService.configure(
                        new pl.pizzaflow.client.menu.ConfigurePizzaRequest(
                                menuItem.getId(), size, dough, cartItem.addonIds()));
                unitPrice = configuration.unitPrice();
                addons = configuration.addons();
            } else {
                if (size != null || dough != null || (cartItem.addonIds() != null && !cartItem.addonIds().isEmpty())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Rozmiar, ciasto i dodatki można wybrać tylko dla pizzy");
                }
                unitPrice = menuItem.getBasePrice();
                addons = List.of();
            }

            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(cartItem.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            lines.add(new CartLineResponse(
                    menuItem.getId(), menuItem.getName(), menuItem.getCategory(), cartItem.quantity(),
                    size, dough, addons, unitPrice, lineTotal));
        }

        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        Coupon coupon = resolveCoupon(request.couponCode(), subtotal);
        BigDecimal discount = coupon == null
                ? ZERO
                : subtotal.multiply(BigDecimal.valueOf(coupon.getDiscountPercent()))
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal discountedSubtotal = subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP);
        DeliveryZone zone = request.deliveryZoneCode() == null
                ? null
                : DeliveryZone.fromCode(request.deliveryZoneCode());
        BigDecimal minimum = zone == null ? ZERO : zone.getMinimumOrderAmount();
        BigDecimal deliveryFee = zone == null ? ZERO : zone.getDeliveryFee();
        boolean meetsMinimum = zone != null && discountedSubtotal.compareTo(minimum) >= 0;
        String message = zone == null
                ? "Najpierw sprawdź adres dostawy, aby ustalić strefę i kwotę minimalną"
                : meetsMinimum ? "Koszyk spełnia minimalną kwotę zamówienia"
                        : "Po naliczeniu rabatu koszyk nie osiąga kwoty minimalnej dla wybranej strefy";

        return new CartSummary(
                List.copyOf(lines),
                subtotal,
                coupon == null ? null : coupon.getCode(),
                discount,
                deliveryFee,
                discountedSubtotal.add(deliveryFee).setScale(2, RoundingMode.HALF_UP),
                minimum,
                meetsMinimum,
                message);
    }

    private Coupon resolveCoupon(String code, BigDecimal subtotal) {
        if (code == null || code.isBlank()) {
            return null;
        }

        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        Coupon coupon = couponRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kod rabatowy nie istnieje"));
        if (!coupon.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kod rabatowy jest nieaktywny");
        }
        if (subtotal.compareTo(coupon.getMinimumAmount()) < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Wartość koszyka jest za niska dla tego kodu rabatowego");
        }
        return coupon;
    }
}
