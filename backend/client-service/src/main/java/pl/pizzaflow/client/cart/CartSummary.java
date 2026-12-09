package pl.pizzaflow.client.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartSummary(
        List<CartLineResponse> items,
        BigDecimal subtotal,
        String couponCode,
        BigDecimal discount,
        BigDecimal deliveryFee,
        BigDecimal total,
        BigDecimal minimumOrderAmount,
        boolean meetsMinimumOrder,
        String message) {
}
