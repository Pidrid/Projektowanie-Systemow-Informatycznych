package pl.pizzaflow.client.delivery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

@Component
public class MapApiClient {

    private final RestClient nominatimClient;
    private final RestClient routeClient;
    private final String orsApiKey;
    private final String originLatitude;
    private final String originLongitude;

    public MapApiClient(
            RestClient nominatimRestClient,
            RestClient openRouteServiceRestClient,
            @Value("${app.maps.ors-api-key}") String orsApiKey,
            @Value("${app.maps.origin-latitude}") String originLatitude,
            @Value("${app.maps.origin-longitude}") String originLongitude) {
        this.nominatimClient = nominatimRestClient;
        this.routeClient = openRouteServiceRestClient;
        this.orsApiKey = orsApiKey;
        this.originLatitude = originLatitude;
        this.originLongitude = originLongitude;
    }

    public RouteEstimate estimate(DeliveryEstimateRequest address) {
        if (orsApiKey.isBlank()) {
            throw new MapIntegrationException("OpenRouteService API key is not configured");
        }
        if (originLatitude.isBlank() || originLongitude.isBlank()) {
            throw new MapIntegrationException("Pizzeria coordinates are not configured");
        }

        BigDecimal latitude = new BigDecimal(originLatitude);
        BigDecimal longitude = new BigDecimal(originLongitude);
        if (!isValidCoordinates(latitude, longitude)) {
            throw new IllegalStateException("Configured pizzeria coordinates are outside valid ranges");
        }
        Coordinates destination = geocode(address);
        RouteResponse response = routeClient.post()
                .uri("/v2/directions/driving-car")
                .header("Authorization", orsApiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RouteRequest(List.of(List.of(
                        longitude.doubleValue(),
                        latitude.doubleValue()), List.of(
                        destination.longitude().doubleValue(),
                        destination.latitude().doubleValue()))))
                .retrieve()
                .body(RouteResponse.class);

        if (response == null
                || response.features() == null
                || response.features().isEmpty()
                || response.features().getFirst().properties() == null
                || response.features().getFirst().properties().summary() == null) {
            throw new MapIntegrationException("OpenRouteService returned no route summary");
        }

        RouteSummary summary = response.features().getFirst().properties().summary();
        if (summary.distance() == null
                || summary.duration() == null
                || !Double.isFinite(summary.distance())
                || !Double.isFinite(summary.duration())
                || summary.distance() < 0
                || summary.duration() < 0) {
            throw new MapIntegrationException("OpenRouteService returned invalid route metrics");
        }
        BigDecimal distanceKm = BigDecimal.valueOf(summary.distance())
                .divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP);
        int routeMinutes = (int) Math.ceil(summary.duration() / 60.0);
        return new RouteEstimate(distanceKm, routeMinutes, destination.latitude(), destination.longitude());
    }

    private Coordinates geocode(DeliveryEstimateRequest address) {
        List<GeocodedAddress> results = nominatimClient.get()
                .uri(uriBuilder -> buildGeocodingUri(uriBuilder, address))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        if (results == null || results.isEmpty()) {
            throw new MapIntegrationException("OpenStreetMap could not find the requested address");
        }

        GeocodedAddress result = results.getFirst();
        if (result.lat() == null || result.lon() == null) {
            throw new MapIntegrationException("OpenStreetMap returned no coordinates for the address");
        }
        try {
            Coordinates coordinates = new Coordinates(new BigDecimal(result.lat()), new BigDecimal(result.lon()));
            if (!isValidCoordinates(coordinates.latitude(), coordinates.longitude())) {
                throw new MapIntegrationException("OpenStreetMap returned coordinates outside valid ranges");
            }
            return coordinates;
        } catch (NumberFormatException exception) {
            throw new MapIntegrationException("OpenStreetMap returned invalid address coordinates");
        }
    }

    private static java.net.URI buildGeocodingUri(UriBuilder uriBuilder, DeliveryEstimateRequest address) {
        String street = address.street().trim() + " " + address.houseNumber().trim();
        if (address.apartmentNumber() != null && !address.apartmentNumber().isBlank()) {
            street += "/" + address.apartmentNumber().trim();
        }
        return uriBuilder.path("/search")
                .queryParam("street", street)
                .queryParam("postalcode", address.postalCode().trim())
                .queryParam("city", address.city().trim())
                .queryParam("country", "Poland")
                .queryParam("format", "jsonv2")
                .queryParam("limit", 1)
                .build();
    }

    private static boolean isValidCoordinates(BigDecimal latitude, BigDecimal longitude) {
        return latitude.abs().compareTo(BigDecimal.valueOf(90)) <= 0
                && longitude.abs().compareTo(BigDecimal.valueOf(180)) <= 0;
    }

    public record RouteEstimate(BigDecimal distanceKm, int routeMinutes, BigDecimal latitude, BigDecimal longitude) {
    }

    private record Coordinates(BigDecimal latitude, BigDecimal longitude) {
    }

    private record GeocodedAddress(String lat, String lon) {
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
