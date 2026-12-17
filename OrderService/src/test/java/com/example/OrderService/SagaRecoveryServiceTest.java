package com.example.OrderService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.PaymentStatusResponse;
import com.example.OrderService.Dto.ReservationRequest;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderItem;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.OrderStatus;
import com.example.OrderService.Entity.PaymentStatus;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.OrderClientService;
import com.example.OrderService.ServiceImpl.SagaRecoveryService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SagaRecoveryServiceTest {

    @Mock
    private OrderSagaRepository sagaRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderClientService orderClientService;

    @InjectMocks
    private SagaRecoveryService sagaRecoveryService;

    private OrderSaga saga;

    private Order order;

    private final Long orderId = 100L;

    private final String secret = "test-secret";

    @BeforeEach
    void setUp() {

        ReflectionTestUtils.setField(
                sagaRecoveryService,
                "internalServiceSecret",
                secret
        );

        saga = OrderSaga.builder()
                .id(1L)
                .orderId(orderId)
                .status(SagaStatus.COMPENSATING)
                .retryCount(0)
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .build();

        order = Order.builder()
                .id(orderId)
                .plantId(10L)
                .quantity(2)
                .customerEmail("customer@test.com")
                .status(OrderStatus.PENDING_PAYMENT)
                .items(new ArrayList<>())
                .build();
    }

    private PaymentStatusResponse paymentResponse(PaymentStatus status) {

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setOrderId(orderId);
        response.setPaymentStatus(status);

        return response;
    }

    @Test
    void recover_NullOrderId_ThrowsException() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaRecoveryService.recover(null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());

        verifyNoInteractions(
                sagaRepository,
                orderRepository,
                orderClientService
        );
    }

    @Test
    void recover_SagaNotFound_ReturnsNormally() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        verify(orderClientService, never())
                .getPaymentStatus(anyLong(), anyString());
    }

    @Test
    void recover_SagaNotCompensating_ReturnsNormally() {

        saga.setStatus(SagaStatus.COMPLETED);

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        verifyNoInteractions(orderRepository, orderClientService);
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void recover_NextRetryTimeInFuture_ReturnsNormally() {

        saga.setNextRetryAt(LocalDateTime.now().plusMinutes(5));

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        verifyNoInteractions(orderRepository, orderClientService);
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void recover_NullPaymentResponse_SchedulesRetry() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(null);

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(1, saga.getRetryCount());
        assertNotNull(saga.getFailureReason());
        assertNotNull(saga.getNextRetryAt());

        verify(sagaRepository).save(saga);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void recover_NullPaymentStatus_SchedulesRetry() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(null));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(1, saga.getRetryCount());
        assertTrue(saga.getFailureReason().contains("Unable to determine"));

        verify(sagaRepository).save(saga);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void recover_PaymentSuccess_DefersRecovery() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.SUCCESS));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(
                "Payment successful. Order confirmation must be retried.",
                saga.getFailureReason()
        );
        assertNotNull(saga.getNextRetryAt());

        verify(sagaRepository).save(saga);
        verifyNoInteractions(orderRepository);

        verify(orderClientService, never())
                .releaseReservation(anyString(), any(ReservationRequest.class));
    }


@Test
void recover_PaymentCreated_DefersRecoveryWhenExpiryCannotBeConfirmed() {

    when(sagaRepository.findByOrderIdForUpdate(orderId))
            .thenReturn(Optional.of(saga));

    when(orderClientService.getPaymentStatus(orderId, secret))
            .thenReturn(paymentResponse(PaymentStatus.CREATED));

    when(orderClientService.expirePayment(orderId, secret))
            .thenReturn(null);

    assertDoesNotThrow(
            () -> sagaRecoveryService.recover(orderId)
    );

    assertEquals(
            "Unable to confirm payment expiry for order: " + orderId,
            saga.getFailureReason()
    );

    assertNotNull(saga.getNextRetryAt());

    assertEquals(SagaStatus.COMPENSATING, saga.getStatus());

    verify(orderClientService).getPaymentStatus(orderId, secret);

    verify(orderClientService).expirePayment(orderId, secret);

    verify(sagaRepository).save(saga);

    verifyNoInteractions(orderRepository);
}

    @Test
    void recover_PaymentRefunded_SchedulesRetry() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.REFUNDED));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertTrue(saga.getFailureReason().contains("Unexpected payment status"));

        verify(sagaRepository).save(saga);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void recover_OrderNotFound_SchedulesRetry() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.FAILED));

        when(orderRepository.findWithItemsById(orderId))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertTrue(saga.getFailureReason().contains("Order not found"));
        assertEquals(1, saga.getRetryCount());

        verify(sagaRepository).save(saga);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void recover_FailedPayment_SingleItemOrder_Success() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.FAILED));

        when(orderRepository.findWithItemsById(orderId))
                .thenReturn(Optional.of(order));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaRecoveryService.recover(orderId);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(SagaStatus.COMPENSATED, saga.getStatus());
        assertNull(saga.getFailureReason());
        assertNull(saga.getNextRetryAt());

        verify(orderClientService).releaseReservation(
                eq(secret),
                argThat(request ->
                        request.getOrderId().equals(orderId)
                        && request.getPlantId().equals(10L)
                        && request.getQuantity().equals(2)
                )
        );

        verify(orderRepository).save(order);
        verify(sagaRepository).save(saga);
    }

    @Test
    void recover_ExpiredPayment_MultipleItems_Success() {

        OrderItem item1 = OrderItem.builder()
                .plantId(10L)
                .quantity(2)
                .build();

        OrderItem item2 = OrderItem.builder()
                .plantId(20L)
                .quantity(3)
                .build();

        order.setItems(List.of(item1, item2));

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.EXPIRED));

        when(orderRepository.findWithItemsById(orderId))
                .thenReturn(Optional.of(order));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaRecoveryService.recover(orderId);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(SagaStatus.COMPENSATED, saga.getStatus());

        verify(orderClientService, times(2)).releaseReservation(
                eq(secret),
                any(ReservationRequest.class)
        );

        verify(orderRepository).save(order);
        verify(sagaRepository).save(saga);
    }

    @Test
    void recover_ReleaseReservationFails_SchedulesRetry() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenReturn(paymentResponse(PaymentStatus.FAILED));

        when(orderRepository.findWithItemsById(orderId))
                .thenReturn(Optional.of(order));

        doThrow(new RuntimeException("Stock service unavailable"))
                .when(orderClientService)
                .releaseReservation(
                        eq(secret),
                        any(ReservationRequest.class)
                );

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals("Stock service unavailable", saga.getFailureReason());
        assertEquals(1, saga.getRetryCount());
        assertNotNull(saga.getNextRetryAt());

        verify(orderRepository, never()).save(any());
        verify(sagaRepository).save(saga);
    }

    @Test
    void recover_FailureWithNullRetryCount_SetsRetryCountToOne() {

        saga.setRetryCount(null);

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenThrow(new RuntimeException("Payment service unavailable"));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(1, saga.getRetryCount());
        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(
                "Payment service unavailable",
                saga.getFailureReason()
        );

        verify(sagaRepository).save(saga);
    }

    @Test
    void recover_FailureWithExistingRetryCount_IncrementsRetryCount() {

        saga.setRetryCount(4);

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(orderId, secret))
                .thenThrow(new RuntimeException("Payment service unavailable"));

        assertDoesNotThrow(
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals(5, saga.getRetryCount());
        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());

        verify(sagaRepository).save(saga);
    }

    @Test
    void recover_RepositoryThrowsBeforeSagaFound_PropagatesException() {

        when(sagaRepository.findByOrderIdForUpdate(orderId))
                .thenThrow(new RuntimeException("Database unavailable"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> sagaRecoveryService.recover(orderId)
        );

        assertEquals("Database unavailable", exception.getMessage());
    }
}
