package pl.pizzaflow.kitchen.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OvenLoadCalculatorTests {

    private final OvenLoadCalculator calculator = new OvenLoadCalculator();

    @Test
    void calculatesExactOvenCapacityBoundaries() {
        assertThat(calculator.calculateWaitingMinutes(0, 0, 0, 4, 8, 2)).isEqualTo(0);
        assertThat(calculator.calculateWaitingMinutes(0, 0, 1, 4, 8, 2)).isEqualTo(10);
        assertThat(calculator.calculateWaitingMinutes(0, 0, 4, 4, 8, 2)).isEqualTo(10);
        assertThat(calculator.calculateWaitingMinutes(0, 0, 5, 4, 8, 2)).isEqualTo(18);
        assertThat(calculator.calculateWaitingMinutes(0, 0, 8, 4, 8, 2)).isEqualTo(18);
        assertThat(calculator.calculateWaitingMinutes(0, 0, 9, 4, 8, 2)).isEqualTo(26);
    }

    @Test
    void includesActiveOnlineAndDineInPizzasInEstimate() {
        // 3 active online + 2 dine-in + 1 new = 6 -> ceil(6/4)*8 + 2 = 18
        assertThat(calculator.calculateWaitingMinutes(3, 2, 1, 4, 8, 2)).isEqualTo(18);
        // 2 active online + 2 dine-in + 0 new = 4 -> ceil(4/4)*8 + 2 = 10
        assertThat(calculator.calculateWaitingMinutes(2, 2, 0, 4, 8, 2)).isEqualTo(10);
    }

    @Test
    void rejectsInvalidOvenParameters() {
        assertThatThrownBy(() -> calculator.calculateWaitingMinutes(0, 0, 1, 0, 8, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculateWaitingMinutes(0, 0, 1, 4, 0, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
