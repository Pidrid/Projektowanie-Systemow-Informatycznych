package pl.pizzaflow.kitchen.integration;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import pl.pizzaflow.kitchen.config.KitchenSettings;
import pl.pizzaflow.kitchen.order.KitchenOrder;

@Component
public class RouteTimeClient {

    private static final Logger log = LoggerFactory.getLogger(RouteTimeClient.class);

    private final RestClient orsClient;
    private final String orsApiKey;
    private final String originLatitude;
    private final String originLongitude;
    private final KitchenSettings kitchenSettings;

    public RouteTimeClient(
            @Qualifier("openRouteServiceRestClient") RestClient orsClient,
            @Value("${app.maps.ors-api-key:}") String orsApiKey,
            @Value("${app.maps.origin-latitude:}") String originLatitude,
            @Value("${app.maps.origin-longitude:}") String originLongitude,
            KitchenSettings kitchenSettings) {
        this.orsClient = orsClient;
        this.orsApiKey = orsApiKey;
        this.originLatitude = originLatitude;
        this.originLongitude = originLongitude;
        this.kitchenSettings = kitchenSettings;
    }

    public RouteTimeEstimate estimateRouteMinutes(List<KitchenOrder> orders) {
        int fallbackMinutes = orders.stream()
                .mapToInt(KitchenOrder::getRouteMinutes)
                .filter(minutes -> minutes > 0)
                .max()
                .orElse(kitchenSettings.fallbackRouteMinutes());

        if (orsApiKey == null || orsApiKey.isBlank()
                || originLatitude == null || originLatitude.isBlank()
                || originLongitude == null || originLongitude.isBlank()) {
            return new RouteTimeEstimate(fallbackMinutes, true);
        }

        boolean allHaveCoordinates = orders.stream()
                .allMatch(o -> o.getDeliveryLatitude() != null && o.getDeliveryLongitude() != null);
        if (!allHaveCoordinates) {
            return new RouteTimeEstimate(fallbackMinutes, true);
        }

        try {
            List<List<Double>> waypoints = new ArrayList<>();
            waypoints.add(List.of(
                    new BigDecimal(originLongitude).doubleValue(),
                    new BigDecimal(originLatitude).doubleValue()));
            for (KitchenOrder order : orders) {
                waypoints.add(List.of(
                        order.getDeliveryLongitude().doubleValue(),
                        order.getDeliveryLatitude().doubleValue()));
            }

            RouteResponse response = orsClient.post()
                    .uri("/v2/directions/driving-car")
                    .header("Authorization", orsApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RouteRequest(waypoints))
                    .retrieve()
                    .body(RouteResponse.class);

            if (response == null
                    || response.features() == null
                    || response.features().isEmpty()
                    || response.features().getFirst().properties() == null
                    || response.features().getFirst().properties().summary() == null
                    || response.features().getFirst().properties().summary().duration() == null) {
                return new RouteTimeEstimate(fallbackMinutes, true);
            }

            double durationSeconds = response.features().getFirst().properties().summary().duration();
            if (!Double.isFinite(durationSeconds) || durationSeconds < 0) {
                return new RouteTimeEstimate(fallbackMinutes, true);
            }

            int routeMinutes = Math.max(1, (int) Math.ceil(durationSeconds / 60.0));
            return new RouteTimeEstimate(routeMinutes, false);
        } catch (RestClientException | NumberFormatException ex) {
            log.warn("OpenRouteService route estimate failed, using fallback {} min: {}",
                    fallbackMinutes, ex.getMessage());
            return new RouteTimeEstimate(fallbackMinutes, true);
        }
    }

    public record RouteTimeEstimate(int routeMinutes, boolean fallbackUsed) {
    }

    private record RouteRequest(List<List<Double>> coordinates) {
    }

    private record RouteResponse(List<RouteFeature> features) {
    }

    private record RouteFeature(RouteProperties properties) {
    }

    private record RouteProperties(RouteSummary summary) {
    }

    private record RouteSummary(Double distance, Double duration) {
    }
}
