package pl.pizzaflow.client.delivery;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.delivery")
public record DeliverySettings(int fallbackZoneCode, Map<String, Integer> postalCodeZones) {

    public DeliverySettings {
        postalCodeZones = postalCodeZones == null ? Map.of() : Map.copyOf(postalCodeZones);
    }
}
