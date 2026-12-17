package com.example.order_tracking.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.order_tracking.Entity.OrderTracking;


public interface OrderTrackingRepository
        extends JpaRepository<OrderTracking, Long> {

    Optional<OrderTracking> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);
}
