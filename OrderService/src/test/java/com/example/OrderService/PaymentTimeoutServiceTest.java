package com.example.OrderService;

import com.example.OrderService.Dto.PaymentStatusResponse;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.PaymentStatus;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.OrderClientService;
import com.example.OrderService.ServiceImpl.PaymentTimeoutService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentTimeoutServiceTest {

    @Mock
    private OrderSagaRepository sagaRepository;

    @Mock
    private OrderClientService orderClientService;

    @InjectMocks
    private PaymentTimeoutService paymentTimeoutService;

    private final String internalSecret = "test-secret";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                paymentTimeoutService,
                "internalServiceSecret",
                internalSecret
        );
    }

    @Test
    void processTimeout_WhenOrderIdIsNull_ShouldThrowException() {

        assertThrows(RuntimeException.class,
                () -> paymentTimeoutService.processTimeout(null));

        verifyNoInteractions(sagaRepository, orderClientService);
    }

    @Test
    void processTimeout_WhenSagaDoesNotExist_ShouldReturnWithoutProcessing() {

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> paymentTimeoutService.processTimeout(101L));

        verify(sagaRepository, never()).save(any());
        verifyNoInteractions(orderClientService);
    }

    @Test
    void processTimeout_WhenSagaIsNotPaymentPending_ShouldNotProcessPayment() {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(101L);
        saga.setStatus(SagaStatus.COMPLETED);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        paymentTimeoutService.processTimeout(101L);

        verifyNoInteractions(orderClientService);
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void processTimeout_WhenCreatedAtIsNull_ShouldNotProcessPayment() {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(101L);
        saga.setStatus(SagaStatus.PAYMENT_PENDING);
        saga.setCreatedAt(null);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        paymentTimeoutService.processTimeout(101L);

        verifyNoInteractions(orderClientService);
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void processTimeout_WhenPaymentHasNotTimedOut_ShouldNotProcessPayment() {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(101L);
        saga.setStatus(SagaStatus.PAYMENT_PENDING);
        saga.setCreatedAt(LocalDateTime.now().minusMinutes(1));

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        paymentTimeoutService.processTimeout(101L);

        verifyNoInteractions(orderClientService);
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void processTimeout_WhenPaymentStatusResponseIsNull_ShouldNotScheduleCompensation() {

        OrderSaga saga = createTimedOutSaga(101L);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(null);

        paymentTimeoutService.processTimeout(101L);

        verify(sagaRepository, never()).save(any());
    }

    @Test
    void processTimeout_WhenPaymentIsSuccessful_ShouldNotScheduleCompensation() {

        OrderSaga saga = createTimedOutSaga(101L);

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setPaymentStatus(PaymentStatus.SUCCESS);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(response);

        paymentTimeoutService.processTimeout(101L);

        verify(sagaRepository, never()).save(any());
        assertEquals(SagaStatus.PAYMENT_PENDING, saga.getStatus());
    }

    @Test
    void processTimeout_WhenPaymentIsRefunded_ShouldNotScheduleCompensation() {

        OrderSaga saga = createTimedOutSaga(101L);

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setPaymentStatus(PaymentStatus.REFUNDED);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(response);

        paymentTimeoutService.processTimeout(101L);

        verify(sagaRepository, never()).save(any());
        assertEquals(SagaStatus.PAYMENT_PENDING, saga.getStatus());
    }

    @Test
    void processTimeout_WhenPaymentIsCreated_ShouldScheduleCompensation() {

        OrderSaga saga = createTimedOutSaga(101L);

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setPaymentStatus(PaymentStatus.CREATED);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(response);

        paymentTimeoutService.processTimeout(101L);

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(1, saga.getRetryCount());
        assertEquals(
                "Payment was not completed within 2 minutes",
                saga.getFailureReason()
        );
        assertNotNull(saga.getNextRetryAt());

        verify(sagaRepository).save(saga);
    }

    @Test
    void processTimeout_WhenPaymentFailed_ShouldScheduleCompensation() {

        OrderSaga saga = createTimedOutSaga(101L);

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setPaymentStatus(PaymentStatus.FAILED);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(response);

        paymentTimeoutService.processTimeout(101L);

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals(1, saga.getRetryCount());

        verify(sagaRepository).save(saga);
    }

    @Test
    void processTimeout_WhenSagaAlreadyHasRetryCount_ShouldIncrementRetryCount() {

        OrderSaga saga = createTimedOutSaga(101L);
        saga.setRetryCount(3);

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setPaymentStatus(PaymentStatus.FAILED);

        when(sagaRepository.findByOrderIdForUpdate(101L))
                .thenReturn(Optional.of(saga));

        when(orderClientService.getPaymentStatus(101L, internalSecret))
                .thenReturn(response);

        paymentTimeoutService.processTimeout(101L);

        assertEquals(4, saga.getRetryCount());
        verify(sagaRepository).save(saga);
    }

    private OrderSaga createTimedOutSaga(Long orderId) {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(orderId);
        saga.setStatus(SagaStatus.PAYMENT_PENDING);
        saga.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        saga.setRetryCount(0);

        return saga;
    }
}

