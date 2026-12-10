package pl.pizzaflow.kitchen.delivery;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    @EntityGraph(attributePaths = {"courier", "orders"})
    List<Delivery> findByCourierIdAndStatusOrderByDispatchedAtDesc(Long courierId, DeliveryStatus status);

    @EntityGraph(attributePaths = {"courier", "orders"})
    List<Delivery> findByStatusOrderByDispatchedAtDesc(DeliveryStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d where d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") Long id);
}
