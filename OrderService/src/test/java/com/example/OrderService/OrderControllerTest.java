package com.example.OrderService;

import com.example.OrderService.Controller.OrderController;
import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.AssignDeliveryAgentRequest;
import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Entity.OrderStatus;
import com.example.OrderService.Service.OrderService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService service;

    @InjectMocks
    private OrderController orderController;

    private Jwt jwt;
    private OrderResponse orderResponse;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                orderController,
                "internalServiceSecret",
                "test-secret"
        );

        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("customer@test.com")
                .build();

        orderResponse = new OrderResponse();
    }

    @Test
    void createOrder_ShouldReturnCreatedOrder() {

        OrderRequest request = mock(OrderRequest.class);

        when(service.createOrder(request, jwt))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.createOrder(request, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).createOrder(request, jwt);
    }

    @Test
    void createOrderFromCart_ShouldReturnCreatedOrder() {

        when(service.createOrderFromCart(jwt))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.createOrderFromCart(jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).createOrderFromCart(jwt);
    }

    @Test
    void confirmOrder_ShouldReturnConfirmedOrder() {

        Long orderId = 100L;

        when(service.confirmOrder(orderId, jwt))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.confirmOrder(orderId, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).confirmOrder(orderId, jwt);
    }

    @Test
    void getOrderById_ShouldReturnOrder() {

        Long orderId = 100L;

        when(service.getOrderById(orderId))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.getOrderById(orderId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).getOrderById(orderId);
    }

    @Test
    void getAllOrders_ShouldReturnAllOrders() {

        List<OrderResponse> orders = List.of(orderResponse);

        when(service.getAllOrders()).thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getAllOrders();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());

        verify(service).getAllOrders();
    }

    @Test
    void getMyOrders_ShouldReturnCustomerOrders() {

        List<OrderResponse> orders = List.of(orderResponse);

        when(service.getOrdersByCustomer("customer@test.com"))
                .thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getMyOrders(jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());

        verify(service).getOrdersByCustomer("customer@test.com");
    }

    @Test
    void cancelOrder_ShouldReturnCancelledOrder() {

        Long orderId = 100L;

        when(service.cancelOrder(orderId, jwt))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.cancelOrder(orderId, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).cancelOrder(orderId, jwt);
    }

    @Test
    void getOrdersForAdmin_ShouldReturnFilteredOrders() {

        OrderStatus status = OrderStatus.CONFIRMED;
        String search = "customer";

        List<OrderResponse> orders = List.of(orderResponse);

        when(service.getOrdersForAdmin(status, search))
                .thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getOrdersForAdmin(status, search);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());

        verify(service).getOrdersForAdmin(status, search);
    }

    @Test
    void handlePaymentFailure_ShouldScheduleCompensation() {

        Long orderId = 100L;

        ResponseEntity<String> response =
                orderController.handlePaymentFailure(
                        orderId,
                        "test-secret"
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                "Payment failure compensation scheduled for order: 100",
                response.getBody()
        );

        verify(service).schedulePaymentFailureCompensation(orderId);
    }

    @Test
    void handlePaymentFailure_ShouldRejectInvalidSecret() {

        assertThrows(
                OrderServiceException.class,
                () -> orderController.handlePaymentFailure(
                        100L,
                        "wrong-secret"
                )
        );

        verify(service, never())
                .schedulePaymentFailureCompensation(anyLong());
    }

    @Test
    void handlePaymentFailure_ShouldRejectNullSecret() {

        assertThrows(
                OrderServiceException.class,
                () -> orderController.handlePaymentFailure(
                        100L,
                        null
                )
        );

        verify(service, never())
                .schedulePaymentFailureCompensation(anyLong());
    }

    @Test
    void assignDeliveryAgent_ShouldReturnUpdatedOrder() {

        Long orderId = 100L;
        Long agentId = 20L;

        AssignDeliveryAgentRequest request =
                mock(AssignDeliveryAgentRequest.class);

        when(request.getDeliveryAgentId()).thenReturn(agentId);

        when(service.assignDeliveryAgent(orderId, agentId, jwt))
                .thenReturn(orderResponse);

        ResponseEntity<OrderResponse> response =
                orderController.assignDeliveryAgent(
                        orderId,
                        request,
                        jwt
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orderResponse, response.getBody());

        verify(service).assignDeliveryAgent(orderId, agentId, jwt);
    }

    @Test
    void getMyAssignedOrders_ShouldReturnAgentOrders() {

        List<OrderResponse> orders = List.of(orderResponse);

        when(service.getOrdersForDeliveryAgent(jwt))
                .thenReturn(orders);

        ResponseEntity<List<OrderResponse>> response =
                orderController.getMyAssignedOrders(jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(orders, response.getBody());

        verify(service).getOrdersForDeliveryAgent(jwt);
    }
}
