
package com.example.OrderService.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(Long id);

    @EntityGraph(attributePaths = "items")
    List<Order> findByCustomerEmail(String customerEmail);

    @EntityGraph(attributePaths = "items")
    List<Order> findAll();

    long countByStatus(OrderStatus status);

    @EntityGraph(attributePaths = "items")
    List<Order> findAllByOrderByOrderDateDesc();

    @EntityGraph(attributePaths = "items")
    List<Order> findByStatusOrderByOrderDateDesc(OrderStatus status);

    @EntityGraph(attributePaths = "items")
    List<Order> findByCustomerEmailContainingIgnoreCaseOrderByOrderDateDesc(
            String customerEmail
    );

    @EntityGraph(attributePaths = "items")
    List<Order> findByStatusAndCustomerEmailContainingIgnoreCaseOrderByOrderDateDesc(
            OrderStatus status,
            String customerEmail
    );
    
    @EntityGraph(attributePaths = "items")
    List<Order> findByDeliveryAgentIdOrderByOrderDateDesc(
        Long deliveryAgentId
    );
}
