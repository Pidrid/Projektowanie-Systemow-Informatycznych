package pl.pizzaflow.kitchen.config;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import pl.pizzaflow.kitchen.delivery.Courier;
import pl.pizzaflow.kitchen.delivery.CourierRepository;
import pl.pizzaflow.kitchen.delivery.DeliveryZoneConfig;
import pl.pizzaflow.kitchen.delivery.DeliveryZoneConfigRepository;
import pl.pizzaflow.kitchen.ingredient.IngredientAvailability;
import pl.pizzaflow.kitchen.ingredient.IngredientAvailabilityRepository;
import pl.pizzaflow.kitchen.queue.KitchenQueueState;
import pl.pizzaflow.kitchen.queue.KitchenQueueStateRepository;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class KitchenDataSeeder implements ApplicationRunner {

    private final KitchenQueueStateRepository queueStateRepository;
    private final DeliveryZoneConfigRepository deliveryZoneConfigRepository;
    private final CourierRepository courierRepository;
    private final IngredientAvailabilityRepository ingredientAvailabilityRepository;
    private final KitchenSettings kitchenSettings;

    public KitchenDataSeeder(
            KitchenQueueStateRepository queueStateRepository,
            DeliveryZoneConfigRepository deliveryZoneConfigRepository,
            CourierRepository courierRepository,
            IngredientAvailabilityRepository ingredientAvailabilityRepository,
            KitchenSettings kitchenSettings) {
        this.queueStateRepository = queueStateRepository;
        this.deliveryZoneConfigRepository = deliveryZoneConfigRepository;
        this.courierRepository = courierRepository;
        this.ingredientAvailabilityRepository = ingredientAvailabilityRepository;
        this.kitchenSettings = kitchenSettings;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedQueueState();
        seedDeliveryZones();
        seedCouriers();
        seedIngredients();
    }

    private void seedQueueState() {
        if (queueStateRepository.existsById(KitchenQueueState.SINGLETON_ID)) {
            return;
        }
        queueStateRepository.save(new KitchenQueueState(
                KitchenQueueState.SINGLETON_ID,
                kitchenSettings.ovenCapacity(),
                kitchenSettings.bakeCycleMinutes(),
                kitchenSettings.packingMinutes(),
                0));
    }

    private void seedDeliveryZones() {
        if (deliveryZoneConfigRepository.count() > 0) {
            return;
        }
        deliveryZoneConfigRepository.saveAll(List.of(
                new DeliveryZoneConfig(1, "Zone 1", new BigDecimal("3.00"), new BigDecimal("6.00"), new BigDecimal("35.00")),
                new DeliveryZoneConfig(2, "Zone 2", new BigDecimal("6.00"), new BigDecimal("12.00"), new BigDecimal("50.00")),
                new DeliveryZoneConfig(3, "Zone 3", new BigDecimal("10.00"), new BigDecimal("18.00"), new BigDecimal("75.00"))));
    }

    private void seedCouriers() {
        if (courierRepository.count() > 0) {
            return;
        }
        courierRepository.saveAll(List.of(
                new Courier(4L, "Courier Test", "500400300", true),
                new Courier(null, "Marek Kowalski", "500400301", true),
                new Courier(null, "Anna Nowak", "500400302", true)));
    }

    private void seedIngredients() {
        if (ingredientAvailabilityRepository.count() > 0) {
            return;
        }
        ingredientAvailabilityRepository.saveAll(List.of(
                new IngredientAvailability("Podwójny ser", 1L, true),
                new IngredientAvailability("Jalapeno", 2L, true),
                new IngredientAvailability("Szynka", 3L, true),
                new IngredientAvailability("Pieczarki", 4L, true),
                new IngredientAvailability("Rukola", 5L, true)));
    }
}
