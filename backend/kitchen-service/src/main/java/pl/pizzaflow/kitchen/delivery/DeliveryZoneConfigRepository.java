package pl.pizzaflow.kitchen.delivery;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryZoneConfigRepository extends JpaRepository<DeliveryZoneConfig, Long> {

    Optional<DeliveryZoneConfig> findByZoneCode(int zoneCode);
}
