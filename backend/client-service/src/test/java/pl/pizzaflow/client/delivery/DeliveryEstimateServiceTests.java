package pl.pizzaflow.client.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeliveryEstimateServiceTests {

    @Mock
    private MapApiClient mapApiClient;

    @InjectMocks
    private DeliveryEstimateService deliveryEstimateService;

    @Test
    void usesTheMostSpecificConfiguredPostalPrefixForMapFailures() {
        DeliverySettings settings = new DeliverySettings(1, Map.of("50", 2, "501", 3));
        deliveryEstimateService = new DeliveryEstimateService(mapApiClient, settings);
        DeliveryEstimateRequest request = new DeliveryEstimateRequest(
                "Testowa", "1", null, "50-123", "Wroclaw");
        when(mapApiClient.estimate(request))
                .thenThrow(new MapIntegrationException("simulated map outage"));

        DeliveryEstimateResponse response = deliveryEstimateService.estimate(request);

        assertThat(response.zoneCode()).isEqualTo(3);
        assertThat(response.fallbackUsed()).isTrue();
        assertThat(response.distanceKm()).isNull();
        assertThat(response.message()).contains("zweryfikuj adres");
    }
}
