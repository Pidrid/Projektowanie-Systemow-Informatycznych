package pl.pizzaflow.client.delivery;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
public class DeliveryEstimateService {

    private static final Logger logger = LoggerFactory.getLogger(DeliveryEstimateService.class);

    private final MapApiClient mapApiClient;
    private final DeliverySettings deliverySettings;

    public DeliveryEstimateService(MapApiClient mapApiClient, DeliverySettings deliverySettings) {
        this.mapApiClient = mapApiClient;
        this.deliverySettings = deliverySettings;
    }

    public DeliveryEstimateResponse estimate(DeliveryEstimateRequest request) {
        try {
            MapApiClient.RouteEstimate route = mapApiClient.estimate(request);
            DeliveryZone zone = DeliveryZone.fromDistance(route.distanceKm());
            return new DeliveryEstimateResponse(
                    zone.getCode(),
                    route.distanceKm(),
                    route.routeMinutes(),
                    route.latitude(),
                    route.longitude(),
                    zone.getDeliveryFee(),
                    zone.getMinimumOrderAmount(),
                    false,
                    "Odległość i czas przejazdu wyznaczono na podstawie trasy drogowej");
        } catch (RestClientException | MapIntegrationException exception) {
            DeliveryZone fallbackZone = resolveFallbackZone(request.postalCode());
            logger.warn("Map route lookup failed; using configured fallback delivery zone {}", fallbackZone.getCode());
            return new DeliveryEstimateResponse(
                    fallbackZone.getCode(),
                    null,
                    null,
                    null,
                    null,
                    fallbackZone.getDeliveryFee(),
                    fallbackZone.getMinimumOrderAmount(),
                    true,
                    "Nie udało się potwierdzić trasy. Pokazano orientacyjną strefę; zweryfikuj adres z pizzerią");
        }
    }

    private DeliveryZone resolveFallbackZone(String postalCode) {
        String normalizedPostalCode = postalCode.replaceAll("[^0-9]", "");
        Map.Entry<String, Integer> match = deliverySettings.postalCodeZones().entrySet().stream()
                .filter(entry -> normalizedPostalCode.startsWith(entry.getKey().replaceAll("[^0-9]", "")))
                .max(Comparator.comparingInt(entry -> entry.getKey().replaceAll("[^0-9]", "").length()))
                .orElse(null);
        int code = match == null ? deliverySettings.fallbackZoneCode() : match.getValue();
        return DeliveryZone.fromCode(code);
    }
}
