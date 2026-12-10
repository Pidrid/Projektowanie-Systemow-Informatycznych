package pl.pizzaflow.kitchen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kitchen")
public record KitchenSettings(
        int ovenCapacity,
        int bakeCycleMinutes,
        int packingMinutes,
        int maxOrdersPerDelivery,
        int fallbackRouteMinutes) {

    public KitchenSettings {
        if (ovenCapacity <= 0) {
            ovenCapacity = 4;
        }
        if (bakeCycleMinutes <= 0) {
            bakeCycleMinutes = 8;
        }
        if (packingMinutes < 0) {
            packingMinutes = 2;
        }
        if (maxOrdersPerDelivery <= 0) {
            maxOrdersPerDelivery = 3;
        }
        if (fallbackRouteMinutes <= 0) {
            fallbackRouteMinutes = 12;
        }
    }
}
