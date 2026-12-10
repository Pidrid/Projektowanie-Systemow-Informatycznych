package pl.pizzaflow.kitchen.queue;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KitchenTaskRepository extends JpaRepository<KitchenTask, Long> {

    Optional<KitchenTask> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = {"order", "order.items"})
    List<KitchenTask> findByStatusInOrderByQueuePositionAsc(Collection<KitchenTaskStatus> statuses);

    @Query("select coalesce(sum(t.pizzaCount), 0) from KitchenTask t where t.status in :statuses")
    int sumPizzaCountByStatusIn(@Param("statuses") Collection<KitchenTaskStatus> statuses);

    @Query("select coalesce(max(t.queuePosition), 0) from KitchenTask t")
    int findMaxQueuePosition();
}
