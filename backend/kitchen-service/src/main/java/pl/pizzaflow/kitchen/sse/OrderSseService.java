package pl.pizzaflow.kitchen.sse;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import pl.pizzaflow.kitchen.order.KitchenOrder;
import pl.pizzaflow.kitchen.order.OrderStatusChangedEvent;

@Service
public class OrderSseService {

    private static final long EMITTER_TIMEOUT_MS = 1_800_000L;

    private final Map<String, Set<SseEmitter>> emittersByOrder = new ConcurrentHashMap<>();

    public SseEmitter subscribe(KitchenOrder order, int waitingMinutes) {
        String key = normalizeKey(order.getOrderNumber());
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);

        Set<SseEmitter> emitters = emittersByOrder.computeIfAbsent(key, ignored -> new CopyOnWriteArraySet<>());
        emitters.add(emitter);

        emitter.onCompletion(() -> removeEmitter(key, emitter));
        emitter.onTimeout(() -> {
            removeEmitter(key, emitter);
            emitter.complete();
        });
        emitter.onError(ex -> removeEmitter(key, emitter));

        OrderStatusPayload initialPayload = new OrderStatusPayload(
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getUpdatedAt() != null ? order.getUpdatedAt() : Instant.now(),
                order.getEstimatedDeliveryMinutes(),
                waitingMinutes);

        try {
            emitter.send(SseEmitter.event()
                    .name("order-status")
                    .data(initialPayload, MediaType.APPLICATION_JSON));
            if (order.getStatus().isTerminal()) {
                emitter.complete();
                removeEmitter(key, emitter);
            }
        } catch (IOException | IllegalStateException ex) {
            removeEmitter(key, emitter);
            emitter.completeWithError(ex);
        }

        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        String key = normalizeKey(event.orderNumber());
        Set<SseEmitter> emitters = emittersByOrder.get(key);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        OrderStatusPayload payload = new OrderStatusPayload(
                event.orderNumber(),
                event.status().name(),
                event.timestamp(),
                event.estimatedDeliveryMinutes(),
                event.waitingMinutes());

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("order-status")
                        .data(payload, MediaType.APPLICATION_JSON));
                if (event.status().isTerminal()) {
                    emitter.complete();
                    removeEmitter(key, emitter);
                }
            } catch (IOException | IllegalStateException ex) {
                removeEmitter(key, emitter);
                emitter.complete();
            }
        }
    }

    @Scheduled(fixedRate = 15_000L)
    public void sendHeartbeats() {
        emittersByOrder.forEach((key, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("heartbeat")
                            .data("ping"));
                } catch (IOException | IllegalStateException ex) {
                    removeEmitter(key, emitter);
                    emitter.complete();
                }
            }
        });
    }

    public int getActiveSubscriberCount(String orderNumber) {
        Set<SseEmitter> emitters = emittersByOrder.get(normalizeKey(orderNumber));
        return emitters == null ? 0 : emitters.size();
    }

    private void removeEmitter(String key, SseEmitter emitter) {
        emittersByOrder.computeIfPresent(key, (k, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }

    private static String normalizeKey(String orderNumber) {
        return orderNumber == null ? "" : orderNumber.trim().toUpperCase();
    }

    public record OrderStatusPayload(
            String orderNumber,
            String status,
            Instant timestamp,
            int estimatedDeliveryMinutes,
            int waitingMinutes) {
    }
}
