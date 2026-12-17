
package com.example.OrderService.Service;

import java.util.List;

import org.springframework.security.oauth2.jwt.Jwt;

import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Entity.OrderStatus;

public interface OrderService {

    OrderResponse createOrder(OrderRequest request, Jwt jwt);

    OrderResponse createOrderFromCart(Jwt jwt);

    OrderResponse getOrderById(Long id);

    List<OrderResponse> getAllOrders();

    List<OrderResponse> getOrdersByCustomer(String customerEmail);

    OrderResponse cancelOrder(Long id, Jwt jwt);

    OrderResponse confirmOrder(Long orderId, Jwt jwt);

    long getTotalOrders();

    long getPendingOrders();

    List<OrderResponse> getOrdersForAdmin(OrderStatus status, String search);
    void schedulePaymentFailureCompensation(Long orderId);
    
    OrderResponse assignDeliveryAgent(
    	    Long orderId,
    	    Long deliveryAgentId,
    	    Jwt jwt
    	);

    	List<OrderResponse> getOrdersForDeliveryAgent(Jwt jwt);
}
