package com.example.OrderService.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;

import jakarta.persistence.LockModeType;

public interface OrderSagaRepository
        extends JpaRepository<OrderSaga, Long> {

    Optional<OrderSaga> findByOrderId(Long orderId);

    List<OrderSaga> findByStatusInAndNextRetryAtLessThanEqual(
            List<SagaStatus> statuses,
            LocalDateTime time
    );
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM OrderSaga s WHERE s.orderId = :orderId")
    Optional<OrderSaga> findByOrderIdForUpdate(
            @Param("orderId") Long orderId);
    
    List<OrderSaga> findByStatusAndCreatedAtLessThanEqual(
            SagaStatus status,
            LocalDateTime cutoff
    );
}

