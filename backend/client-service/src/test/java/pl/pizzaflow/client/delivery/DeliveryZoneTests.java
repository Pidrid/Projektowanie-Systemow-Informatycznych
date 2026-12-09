package pl.pizzaflow.client.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DeliveryZoneTests {

    @Test
    void assignsExactBoundariesToOneZoneOnly() {
        assertThat(DeliveryZone.fromDistance(new BigDecimal("3.000"))).isEqualTo(DeliveryZone.ZONE_1);
        assertThat(DeliveryZone.fromDistance(new BigDecimal("3.001"))).isEqualTo(DeliveryZone.ZONE_2);
        assertThat(DeliveryZone.fromDistance(new BigDecimal("6.000"))).isEqualTo(DeliveryZone.ZONE_2);
        assertThat(DeliveryZone.fromDistance(new BigDecimal("6.001"))).isEqualTo(DeliveryZone.ZONE_3);
        assertThat(DeliveryZone.fromDistance(new BigDecimal("10.000"))).isEqualTo(DeliveryZone.ZONE_3);
    }

    @Test
    void refusesDeliveryBeyondTenKilometers() {
        assertThatThrownBy(() -> DeliveryZone.fromDistance(new BigDecimal("10.001")))
                .isInstanceOf(ResponseStatusException.class);
    }
}
