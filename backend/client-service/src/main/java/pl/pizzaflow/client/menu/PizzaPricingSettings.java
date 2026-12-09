package pl.pizzaflow.client.menu;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.pricing")
public record PizzaPricingSettings(
        Map<PizzaSize, BigDecimal> sizeSurcharges,
        Map<DoughThickness, BigDecimal> doughSurcharges) {
}
