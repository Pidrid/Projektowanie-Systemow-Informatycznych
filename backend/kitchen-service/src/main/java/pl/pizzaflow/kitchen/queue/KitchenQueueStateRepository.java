package pl.pizzaflow.kitchen.queue;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KitchenQueueStateRepository extends JpaRepository<KitchenQueueState, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from KitchenQueueState q where q.id = :id")
    Optional<KitchenQueueState> findByIdForUpdate(@Param("id") Long id);
}
