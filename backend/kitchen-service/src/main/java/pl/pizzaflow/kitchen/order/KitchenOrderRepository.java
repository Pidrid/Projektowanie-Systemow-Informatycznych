package pl.pizzaflow.kitchen.order;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KitchenOrderRepository extends JpaRepository<KitchenOrder, Long> {

    List<KitchenOrder> findByCustomerIdOrderByPlacedAtDesc(Long customerId);

    @EntityGraph(attributePaths = "items")
    Optional<KitchenOrder> findByOrderNumberIgnoreCase(String orderNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from KitchenOrder o where o.id = :id")
    Optional<KitchenOrder> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from KitchenOrder o where o.id in :ids")
    List<KitchenOrder> findAllByIdInForUpdate(@Param("ids") List<Long> ids);

    @EntityGraph(attributePaths = "items")
    List<KitchenOrder> findByStatusOrderByPlacedAtAsc(OrderStatus status);

    @EntityGraph(attributePaths = "items")
    List<KitchenOrder> findByDeliveryIdOrderByIdAsc(Long deliveryId);
}
