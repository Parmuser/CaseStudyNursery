package com.example.OrderService;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderItem;
import com.example.OrderService.Entity.OrderStatus;

import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.ServiceImpl.OrderClientService;
import com.example.OrderService.ServiceImpl.OrderSagaPersistenceService;
import com.example.OrderService.ServiceImpl.OrderServiceImpl;
import com.example.OrderService.ServiceImpl.SagaTrackingService;
import com.example.OrderService.Mapper.OrderMapper;


import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplConfirmTest {

    @Mock
    private OrderRepository repo;

    @Mock
    private OrderMapper mapper;

    @Mock
    private SagaTrackingService sagaTrackingService;

    @Mock
    private OrderSagaPersistenceService orderSagaPersistenceService;

    @Mock
    private OrderClientService orderClientService;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Jwt jwt;
    private Order order;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                orderService,
                "internalServiceSecret",
                "test-secret"
        );

        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("customer@test.com")
                .build();

        order = new Order();
        order.setId(100L);
        order.setCustomerEmail("customer@test.com");
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setItems(new ArrayList<>());
        order.setPlantId(10L);
        order.setQuantity(2);
    }

    @AfterEach
    void cleanUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenOrderIdIsNull() {
        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(null, jwt)
        );

        verifyNoInteractions(repo);
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenJwtIsNull() {
        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(100L, null)
        );

        verifyNoInteractions(repo);
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenCustomerEmailIsMissing() {

        Jwt invalidJwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("")
                .build();

        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(100L, invalidJwt)
        );

        verifyNoInteractions(repo);
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenOrderDoesNotExist() {
        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(100L, jwt)
        );

        verify(repo).findWithItemsById(100L);
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenCustomerDoesNotOwnOrder() {
        order.setCustomerEmail("another@test.com");

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.of(order));

        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(100L, jwt)
        );

        verify(repo).findWithItemsById(100L);
        verifyNoInteractions(orderClientService);
    }

    @Test
    void confirmOrder_shouldThrowExceptionWhenOrderIsNotPendingPayment() {
        order.setStatus(OrderStatus.CANCELLED);

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.of(order));

        assertThrows(
                OrderServiceException.class,
                () -> orderService.confirmOrder(100L, jwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void confirmOrder_shouldConfirmOrderAndCompleteSaga() {
        OrderResponse expectedResponse = new OrderResponse();

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.of(order));

        when(repo.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(mapper.toResponse(any(Order.class)))
                .thenReturn(expectedResponse);

        TransactionSynchronizationManager.initSynchronization();

        OrderResponse actualResponse =
                orderService.confirmOrder(100L, jwt);

        assertNotNull(actualResponse);
        assertSame(expectedResponse, actualResponse);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());

        verify(orderClientService)
        .confirmReservation(eq("test-secret"), any());

			verify(repo).save(order);
			
			verify(sagaTrackingService)
			        .updateStatus(eq(100L), any());
			
			assertFalse(
			        TransactionSynchronizationManager.getSynchronizations().isEmpty()
			);
    }



@Test
void confirmOrder_shouldNotConfirmReservationWhenOrderIsAlreadyConfirmed() {

    TransactionSynchronizationManager.initSynchronization();

    try {
        order.setStatus(OrderStatus.CONFIRMED);

        OrderResponse expectedResponse = new OrderResponse();

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.of(order));

        when(mapper.toResponse(order))
                .thenReturn(expectedResponse);

        OrderResponse actualResponse =
                orderService.confirmOrder(100L, jwt);

        assertSame(expectedResponse, actualResponse);

        verify(orderClientService, never())
                .confirmReservation(anyString(), any());

        verify(repo, never())
                .save(any(Order.class));

        verify(mapper).toResponse(order);

    } finally {
        TransactionSynchronizationManager.clearSynchronization();
    }
}

}

