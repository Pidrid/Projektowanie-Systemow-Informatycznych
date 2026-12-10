package pl.pizzaflow.kitchen.queue;

public enum KitchenTaskStatus {
    QUEUED,
    PREPARING,
    BAKING,
    COMPLETED,
    CANCELLED;

    public boolean isActiveInKitchen() {
        return this == QUEUED || this == PREPARING || this == BAKING;
    }
}
