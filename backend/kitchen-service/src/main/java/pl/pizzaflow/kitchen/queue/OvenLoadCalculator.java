package pl.pizzaflow.kitchen.queue;

import org.springframework.stereotype.Component;

/**
 * Computes kitchen waiting time in minutes using a deterministic FIFO + oven batch formula:
 *
 * <pre>
 * totalPizzas = activeOnlinePizzas + dineInPizzas + additionalPizzas
 * if (totalPizzas <= 0) return 0
 * ovenCycles = ceil(totalPizzas / ovenCapacity)
 * waitingMinutes = ovenCycles * bakeCycleMinutes + packingMinutes
 * </pre>
 */
@Component
public class OvenLoadCalculator {

    public int calculateWaitingMinutes(
            int activeOnlinePizzas,
            int dineInPizzas,
            int additionalPizzas,
            int ovenCapacity,
            int bakeCycleMinutes,
            int packingMinutes) {
        if (ovenCapacity <= 0) {
            throw new IllegalArgumentException("Oven capacity must be positive");
        }
        if (bakeCycleMinutes <= 0) {
            throw new IllegalArgumentException("Bake cycle minutes must be positive");
        }
        int safeActive = Math.max(0, activeOnlinePizzas);
        int safeDineIn = Math.max(0, dineInPizzas);
        int safeAdditional = Math.max(0, additionalPizzas);
        int safePacking = Math.max(0, packingMinutes);

        int totalPizzas = safeActive + safeDineIn + safeAdditional;
        if (totalPizzas == 0) {
            return 0;
        }
        int ovenCycles = (totalPizzas + ovenCapacity - 1) / ovenCapacity;
        return ovenCycles * bakeCycleMinutes + safePacking;
    }

    public int calculateWaitingMinutes(KitchenQueueState queueState, int activeOnlinePizzas, int additionalPizzas) {
        return calculateWaitingMinutes(
                activeOnlinePizzas,
                queueState.getDineInPizzaCount(),
                additionalPizzas,
                queueState.getOvenCapacity(),
                queueState.getBakeCycleMinutes(),
                queueState.getPackingMinutes());
    }
}
