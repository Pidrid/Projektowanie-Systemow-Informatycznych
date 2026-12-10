package pl.pizzaflow.kitchen.ingredient;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ingredient_availability")
public class IngredientAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "client_addon_id")
    private Long clientAddonId;

    @Column(name = "available", nullable = false)
    private boolean available;

    protected IngredientAvailability() {
    }

    public IngredientAvailability(String name, Long clientAddonId, boolean available) {
        this.name = name;
        this.clientAddonId = clientAddonId;
        this.available = available;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Long getClientAddonId() {
        return clientAddonId;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}
