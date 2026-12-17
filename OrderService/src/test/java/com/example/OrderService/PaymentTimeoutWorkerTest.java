package com.example.OrderService;

import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.PaymentTimeoutService;
import com.example.OrderService.ServiceImpl.PaymentTimeoutWorker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentTimeoutWorkerTest {

    @Mock
    private OrderSagaRepository sagaRepository;

    @Mock
    private PaymentTimeoutService paymentTimeoutService;

    @InjectMocks
    private PaymentTimeoutWorker paymentTimeoutWorker;

    @Test
    void processPaymentTimeouts_WhenNoPendingSagasExist_ShouldNotProcessAnything() {

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of());

        paymentTimeoutWorker.checkPaymentTimeouts();

        verify(sagaRepository).findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class));

        verifyNoInteractions(paymentTimeoutService);
    }

    @Test
    void processPaymentTimeouts_WhenSagaExists_ShouldProcessTimeout() {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(101L);

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(saga));

        paymentTimeoutWorker.checkPaymentTimeouts();

        verify(paymentTimeoutService, times(1)).processTimeout(101L);
    }

    @Test
    void processPaymentTimeouts_WhenMultipleSagasExist_ShouldProcessEachSaga() {

        OrderSaga saga1 = new OrderSaga();
        saga1.setOrderId(101L);

        OrderSaga saga2 = new OrderSaga();
        saga2.setOrderId(102L);

        OrderSaga saga3 = new OrderSaga();
        saga3.setOrderId(103L);

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(saga1, saga2, saga3));

        paymentTimeoutWorker.checkPaymentTimeouts();

        verify(paymentTimeoutService).processTimeout(101L);
        verify(paymentTimeoutService).processTimeout(102L);
        verify(paymentTimeoutService).processTimeout(103L);
        verify(paymentTimeoutService, times(3)).processTimeout(any());
    }

    @Test
    void processPaymentTimeouts_WhenOneTimeoutFails_ShouldContinueWithNextSaga() {

        OrderSaga saga1 = new OrderSaga();
        saga1.setOrderId(101L);

        OrderSaga saga2 = new OrderSaga();
        saga2.setOrderId(102L);

        OrderSaga saga3 = new OrderSaga();
        saga3.setOrderId(103L);

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(saga1, saga2, saga3));

        doThrow(new RuntimeException("Timeout processing failed"))
                .when(paymentTimeoutService).processTimeout(102L);

        assertDoesNotThrow(() -> paymentTimeoutWorker.checkPaymentTimeouts());

        verify(paymentTimeoutService).processTimeout(101L);
        verify(paymentTimeoutService).processTimeout(102L);
        verify(paymentTimeoutService).processTimeout(103L);
    }

    @Test
    void processPaymentTimeouts_WhenRepositoryThrowsException_ShouldNotPropagateException() {

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING), any(LocalDateTime.class)))
                .thenThrow(new RuntimeException("Database unavailable"));

        assertDoesNotThrow(() -> paymentTimeoutWorker.checkPaymentTimeouts());

        verifyNoInteractions(paymentTimeoutService);
    }

    @Test
    void processPaymentTimeouts_ShouldQueryOnlyPaymentPendingSagas() {

        when(sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING),
                any(LocalDateTime.class)))
                .thenReturn(List.of());

        paymentTimeoutWorker.checkPaymentTimeouts();

        verify(sagaRepository).findByStatusAndCreatedAtLessThanEqual(
                eq(SagaStatus.PAYMENT_PENDING),
                any(LocalDateTime.class)
        );
    }
}

