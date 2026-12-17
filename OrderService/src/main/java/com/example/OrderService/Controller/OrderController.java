
package com.example.OrderService.Controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.AssignDeliveryAgentRequest;
import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Dto.OrderSummaryResponse;
import com.example.OrderService.Entity.OrderStatus;
import com.example.OrderService.Service.OrderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private static final Logger log =
            LoggerFactory.getLogger(OrderController.class);

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    private final OrderService service;

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestBody OrderRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received create order request. Customer={}", jwt.getSubject());

        OrderResponse response = service.createOrder(request, jwt);

        log.info("Order creation request completed. OrderId={}", response.getId());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/from-cart")
    public ResponseEntity<OrderResponse> createOrderFromCart(
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received create order from cart request. Customer={}",
                jwt.getSubject());

        OrderResponse response = service.createOrderFromCart(jwt);

        log.info("Cart order creation completed. OrderId={}", response.getId());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/confirm/{id}")
    public ResponseEntity<OrderResponse> confirmOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received order confirmation request. OrderId={}, Customer={}",
                id, jwt.getSubject());

        OrderResponse response = service.confirmOrder(id, jwt);

        log.info("Order confirmation request completed. OrderId={}", id);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long id) {

        log.info("Received get order request. OrderId={}", id);

        OrderResponse response = service.getOrderById(id);

        log.info("Order details retrieved. OrderId={}", id);

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Admin')")
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders() {

        log.info("Admin requested all orders");

        List<OrderResponse> response = service.getAllOrders();

        log.info("All orders retrieved. Count={}", response.size());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/my-orders")
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            @AuthenticationPrincipal Jwt jwt) {

        String customerEmail = jwt.getSubject();

        log.info("Fetching customer orders. Customer={}", customerEmail);

        List<OrderResponse> response =
                service.getOrdersByCustomer(customerEmail);

        log.info("Customer orders retrieved. Customer={}, Count={}",
                customerEmail, response.size());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/cancel/{id}")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received order cancellation request. OrderId={}, Customer={}",
                id, jwt.getSubject());

        OrderResponse response = service.cancelOrder(id, jwt);

        log.info("Order cancellation request completed. OrderId={}", id);

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Admin')")
    @GetMapping("/admin/summary")
    public ResponseEntity<OrderSummaryResponse> getOrderSummary() {

        log.info("Admin requested order summary");

        OrderSummaryResponse response = new OrderSummaryResponse(
                service.getTotalOrders(),
                service.getPendingOrders()
        );

        log.info("Order summary retrieved. TotalOrders={}, PendingOrders={}",
                response.getTotalOrders(), response.getPendingOrders());

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Admin')")
    @GetMapping("/admin")
    public ResponseEntity<List<OrderResponse>> getOrdersForAdmin(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String search) {

        log.info("Admin requested filtered orders. Status={}, Search={}",
                status, search);

        List<OrderResponse> response =
                service.getOrdersForAdmin(status, search);

        log.info("Filtered orders retrieved. Count={}", response.size());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/internal/payment-failure/{orderId}")
    public ResponseEntity<String> handlePaymentFailure(
            @PathVariable Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret) {

        log.info("Received internal payment failure notification. OrderId={}",
                orderId);

        validateInternalService(secret);

        log.info("Internal service authentication successful. OrderId={}",
                orderId);

        service.schedulePaymentFailureCompensation(orderId);

        log.info("Payment failure compensation scheduled. OrderId={}",
                orderId);

        return ResponseEntity.ok(
                "Payment failure compensation scheduled for order: " + orderId);
    }

    private void validateInternalService(String providedSecret) {

        if (providedSecret == null ||
                internalServiceSecret == null ||
                !MessageDigest.isEqual(
                        internalServiceSecret.getBytes(StandardCharsets.UTF_8),
                        providedSecret.getBytes(StandardCharsets.UTF_8))) {

            log.warn("Internal service authentication failed");

            throw new OrderServiceException(
                    "Invalid internal service credentials",
                    HttpStatus.FORBIDDEN
            );
        }

        log.debug("Internal service credentials validated successfully");
    }

    @PreAuthorize("hasRole('Admin')")
    @PutMapping("/admin/{orderId}/assign-agent")
    public ResponseEntity<OrderResponse> assignDeliveryAgent(
            @PathVariable Long orderId,
            @Valid @RequestBody AssignDeliveryAgentRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info(
            "Admin requested delivery agent assignment for orderId: {}",
            orderId
        );

        OrderResponse response = service.assignDeliveryAgent(
            orderId,
            request.getDeliveryAgentId(),
            jwt
        );

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Delivery_Agent')")
    @GetMapping("/agent/my-orders")
    public ResponseEntity<List<OrderResponse>> getMyAssignedOrders(
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Delivery agent requested their assigned orders");

        return ResponseEntity.ok(
            service.getOrdersForDeliveryAgent(jwt)
        );
    }
}
