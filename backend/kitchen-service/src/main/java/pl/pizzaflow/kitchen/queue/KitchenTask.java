package pl.pizzaflow.kitchen.queue;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import pl.pizzaflow.kitchen.order.KitchenOrder;

@Entity
@Table(name = "kitchen_tasks")
public class KitchenTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private KitchenOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "queue_id", nullable = false)
    private KitchenQueueState queue;

    @Column(name = "queue_position", nullable = false)
    private int queuePosition;

    @Column(name = "pizza_count", nullable = false)
    private int pizzaCount;

    @Column(name = "estimated_kitchen_minutes", nullable = false)
    private int estimatedKitchenMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private KitchenTaskStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private Long version;

    protected KitchenTask() {
    }

    public KitchenTask(
            KitchenOrder order,
            KitchenQueueState queue,
            int queuePosition,
            int pizzaCount,
            int estimatedKitchenMinutes,
            KitchenTaskStatus status) {
        this.order = order;
        this.queue = queue;
        this.queuePosition = queuePosition;
        this.pizzaCount = pizzaCount;
        this.estimatedKitchenMinutes = estimatedKitchenMinutes;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public KitchenOrder getOrder() {
        return order;
    }

    public KitchenQueueState getQueue() {
        return queue;
    }

    public int getQueuePosition() {
        return queuePosition;
    }

    public void setQueuePosition(int queuePosition) {
        this.queuePosition = queuePosition;
    }

    public int getPizzaCount() {
        return pizzaCount;
    }

    public int getEstimatedKitchenMinutes() {
        return estimatedKitchenMinutes;
    }

    public void setEstimatedKitchenMinutes(int estimatedKitchenMinutes) {
        this.estimatedKitchenMinutes = estimatedKitchenMinutes;
    }

    public KitchenTaskStatus getStatus() {
        return status;
    }

    public void setStatus(KitchenTaskStatus status) {
        this.status = status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Long getVersion() {
        return version;
    }
}
