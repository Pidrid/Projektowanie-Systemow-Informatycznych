package pl.pizzaflow.kitchen.sse;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.OrderStatus;
import pl.pizzaflow.kitchen.order.OrderStatusChangedEvent;

class OrderSseServiceTests {

    @Test
    void registersSubscriberAndRemovesOnTerminalEvent() {
        OrderSseService service = new OrderSseService();
        KitchenOrder order = sampleOrder("PZ-201", OrderStatus.NEW);

        SseEmitter emitter = service.subscribe(order, 10);
        assertThat(emitter).isNotNull();
        assertThat(service.getActiveSubscriberCount("PZ-201")).isEqualTo(1);

        service.onOrderStatusChanged(new OrderStatusChangedEvent(
                1L, "PZ-201", OrderStatus.PREPARING, Instant.now(), 20, 10));
        assertThat(service.getActiveSubscriberCount("PZ-201")).isEqualTo(1);

        service.onOrderStatusChanged(new OrderStatusChangedEvent(
                1L, "PZ-201", OrderStatus.DELIVERED, Instant.now(), 0, 0));
        assertThat(service.getActiveSubscriberCount("PZ-201")).isZero();
    }

    @Test
    void terminalOrderCompletesImmediatelyOnSubscribe() {
        OrderSseService service = new OrderSseService();
        KitchenOrder order = sampleOrder("PZ-202", OrderStatus.CANCELLED);

        service.subscribe(order, 0);
        assertThat(service.getActiveSubscriberCount("PZ-202")).isZero();
    }

    private static KitchenOrder sampleOrder(String orderNumber, OrderStatus status) {
        return new KitchenOrder(
                orderNumber,
                1L,
                "Customer Test",
                "customer@pizzaflow.local",
                "500100200",
                "Testowa",
                "1",
                null,
                "50-001",
                "Wroclaw",
                null,
                null,
                1,
                new BigDecimal("2.000"),
                10,
                20,
                "CASH",
                "UNPAID",
                new BigDecimal("40.00"),
                BigDecimal.ZERO,
                new BigDecimal("6.00"),
                new BigDecimal("46.00"),
                null,
                null,
                status,
                "track-123");
    }
}
