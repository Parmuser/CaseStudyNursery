package com.example.OrderService;

import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.OrderSagaRecoveryWorker;
import com.example.OrderService.ServiceImpl.SagaRecoveryService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderSagaRecoveryWorkerTest {

    @Mock
    private OrderSagaRepository sagaRepository;

    @Mock
    private SagaRecoveryService sagaRecoveryService;

    @InjectMocks
    private OrderSagaRecoveryWorker recoveryWorker;

    @Test
    void recoverFailedCompensations_WhenNoSagasExist_ShouldNotRecoverAnything() {

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of());

        recoveryWorker.recoverFailedCompensations();

        verify(sagaRepository, times(1))
                .findByStatusInAndNextRetryAtLessThanEqual(
                        anyList(), any(LocalDateTime.class));

        verifyNoInteractions(sagaRecoveryService);
    }

    @Test
    void recoverFailedCompensations_WhenSagaExists_ShouldRecoverSaga() {

        OrderSaga saga = new OrderSaga();
        saga.setOrderId(101L);

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of(saga));

        recoveryWorker.recoverFailedCompensations();

        verify(sagaRecoveryService, times(1)).recover(101L);
    }

    @Test
    void recoverFailedCompensations_WhenMultipleSagasExist_ShouldRecoverEachSaga() {

        OrderSaga saga1 = new OrderSaga();
        saga1.setOrderId(101L);

        OrderSaga saga2 = new OrderSaga();
        saga2.setOrderId(102L);

        OrderSaga saga3 = new OrderSaga();
        saga3.setOrderId(103L);

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of(saga1, saga2, saga3));

        recoveryWorker.recoverFailedCompensations();

        verify(sagaRecoveryService).recover(101L);
        verify(sagaRecoveryService).recover(102L);
        verify(sagaRecoveryService).recover(103L);
        verify(sagaRecoveryService, times(3)).recover(any());
    }

    @Test
    void recoverFailedCompensations_WhenOneRecoveryFails_ShouldContinueWithNextSaga() {

        OrderSaga saga1 = new OrderSaga();
        saga1.setOrderId(101L);

        OrderSaga saga2 = new OrderSaga();
        saga2.setOrderId(102L);

        OrderSaga saga3 = new OrderSaga();
        saga3.setOrderId(103L);

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of(saga1, saga2, saga3));

        doThrow(new RuntimeException("Recovery failed"))
                .when(sagaRecoveryService).recover(102L);

        assertDoesNotThrow(() -> recoveryWorker.recoverFailedCompensations());

        verify(sagaRecoveryService).recover(101L);
        verify(sagaRecoveryService).recover(102L);
        verify(sagaRecoveryService).recover(103L);
    }

    @Test
    void recoverFailedCompensations_WhenRepositoryThrowsException_ShouldNotPropagateException() {

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(), any(LocalDateTime.class)))
                .thenThrow(new RuntimeException("Database unavailable"));

        assertDoesNotThrow(() -> recoveryWorker.recoverFailedCompensations());

        verifyNoInteractions(sagaRecoveryService);
    }

    @Test
    void recoverFailedCompensations_ShouldQueryOnlyCompensatingSagas() {

        when(sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                anyList(),
                any(LocalDateTime.class)))
                .thenReturn(List.of());

        recoveryWorker.recoverFailedCompensations();

        verify(sagaRepository).findByStatusInAndNextRetryAtLessThanEqual(
                eq(List.of(SagaStatus.COMPENSATING)),
                any(LocalDateTime.class)
        );
    }
}

