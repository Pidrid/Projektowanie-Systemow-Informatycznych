package pl.pizzaflow.kitchen.ingredient;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientAvailabilityRepository extends JpaRepository<IngredientAvailability, Long> {

    List<IngredientAvailability> findAllByOrderByIdAsc();

    Optional<IngredientAvailability> findByNameIgnoreCase(String name);
}
