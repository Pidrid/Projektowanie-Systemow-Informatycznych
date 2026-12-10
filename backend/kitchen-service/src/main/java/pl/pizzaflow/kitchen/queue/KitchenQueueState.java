package pl.pizzaflow.kitchen.queue;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "kitchen_queue")
public class KitchenQueueState {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id;

    @Column(name = "oven_capacity", nullable = false)
    private int ovenCapacity;

    @Column(name = "bake_cycle_minutes", nullable = false)
    private int bakeCycleMinutes;

    @Column(name = "packing_minutes", nullable = false)
    private int packingMinutes;

    @Column(name = "dine_in_pizza_count", nullable = false)
    private int dineInPizzaCount;

    @Version
    private Long version;

    protected KitchenQueueState() {
    }

    public KitchenQueueState(Long id, int ovenCapacity, int bakeCycleMinutes, int packingMinutes, int dineInPizzaCount) {
        this.id = id;
        this.ovenCapacity = ovenCapacity;
        this.bakeCycleMinutes = bakeCycleMinutes;
        this.packingMinutes = packingMinutes;
        this.dineInPizzaCount = dineInPizzaCount;
    }

    public Long getId() {
        return id;
    }

    public int getOvenCapacity() {
        return ovenCapacity;
    }

    public void setOvenCapacity(int ovenCapacity) {
        this.ovenCapacity = ovenCapacity;
    }

    public int getBakeCycleMinutes() {
        return bakeCycleMinutes;
    }

    public void setBakeCycleMinutes(int bakeCycleMinutes) {
        this.bakeCycleMinutes = bakeCycleMinutes;
    }

    public int getPackingMinutes() {
        return packingMinutes;
    }

    public void setPackingMinutes(int packingMinutes) {
        this.packingMinutes = packingMinutes;
    }

    public int getDineInPizzaCount() {
        return dineInPizzaCount;
    }

    public void setDineInPizzaCount(int dineInPizzaCount) {
        this.dineInPizzaCount = dineInPizzaCount;
    }

    public Long getVersion() {
        return version;
    }
}
