package pl.pizzaflow.kitchen.order;

public enum OrderStatus {
    NEW,
    ACCEPTED,
    PREPARING,
    BAKING,
    READY,
    IN_DELIVERY,
    DELIVERED,
    CANCELLED;

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }
}
