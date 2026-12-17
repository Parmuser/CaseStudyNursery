package com.example.OrderService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.SagaTrackingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SagaTrackingServiceTest {

    @Mock
    private OrderSagaRepository sagaRepository;

    @InjectMocks
    private SagaTrackingService sagaTrackingService;

    private OrderSaga saga;

    @BeforeEach
    void setUp() {
        saga = OrderSaga.builder()
                .id(1L)
                .orderId(100L)
                .status(SagaStatus.STARTED)
                .retryCount(0)
                .build();
    }

    @Test
    void createSaga_Success() {

        when(sagaRepository.saveAndFlush(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderSaga result = sagaTrackingService.createSaga(100L);

        assertNotNull(result);
        assertEquals(100L, result.getOrderId());
        assertEquals(SagaStatus.STARTED, result.getStatus());
        assertEquals(0, result.getRetryCount());

        verify(sagaRepository).saveAndFlush(any(OrderSaga.class));
    }

    @Test
    void createSaga_NullOrderId_ThrowsException() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.createSaga(null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verifyNoInteractions(sagaRepository);
    }

    @Test
    void updateStatus_Success() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.of(saga));

        saga.setFailureReason("Previous failure");
        saga.setNextRetryAt(java.time.LocalDateTime.now());

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaTrackingService.updateStatus(100L, SagaStatus.COMPLETED);

        assertEquals(SagaStatus.COMPLETED, saga.getStatus());
        assertNull(saga.getFailureReason());
        assertNull(saga.getNextRetryAt());

        verify(sagaRepository).save(saga);
    }

    @Test
    void updateStatus_NullStatus_ThrowsException() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.updateStatus(100L, null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verifyNoInteractions(sagaRepository);
    }

    @Test
    void updateStatus_SagaNotFound_ThrowsException() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.empty());

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.updateStatus(
                        100L,
                        SagaStatus.COMPLETED
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void updateStatus_NullOrderId_ThrowsException() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.updateStatus(
                        null,
                        SagaStatus.COMPLETED
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verifyNoInteractions(sagaRepository);
    }

    @Test
    void scheduleCompensation_Success() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.of(saga));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaTrackingService.scheduleCompensation(
                100L,
                "Stock reservation failed"
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals("Stock reservation failed", saga.getFailureReason());
        assertEquals(1, saga.getRetryCount());
        assertNotNull(saga.getNextRetryAt());

        verify(sagaRepository).save(saga);
    }

    @Test
    void scheduleCompensation_NullRetryCount() {

        saga.setRetryCount(null);

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.of(saga));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaTrackingService.scheduleCompensation(
                100L,
                "Payment failed"
        );

        assertEquals(1, saga.getRetryCount());
        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
    }

    @Test
    void scheduleCompensation_ExistingRetryCount() {

        saga.setRetryCount(3);

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.of(saga));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaTrackingService.scheduleCompensation(
                100L,
                "Reservation release failed"
        );

        assertEquals(4, saga.getRetryCount());
        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
    }

    @Test
    void scheduleCompensation_SagaNotFound() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.empty());

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.scheduleCompensation(
                        100L,
                        "Payment failed"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void scheduleCompensation_NullOrderId() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.scheduleCompensation(
                        null,
                        "Payment failed"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verifyNoInteractions(sagaRepository);
    }

    @Test
    void recordFailure_Success() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.of(saga));

        when(sagaRepository.save(any(OrderSaga.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        sagaTrackingService.recordFailure(
                100L,
                "Order creation failed"
        );

        assertEquals(SagaStatus.COMPENSATING, saga.getStatus());
        assertEquals("Order creation failed", saga.getFailureReason());
        assertEquals(1, saga.getRetryCount());

        verify(sagaRepository).save(saga);
    }

    @Test
    void recordFailure_SagaNotFound() {

        when(sagaRepository.findByOrderId(100L))
                .thenReturn(Optional.empty());

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.recordFailure(
                        100L,
                        "Order creation failed"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(sagaRepository, never()).save(any());
    }

    @Test
    void recordFailure_NullOrderId() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> sagaTrackingService.recordFailure(
                        null,
                        "Order creation failed"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verifyNoInteractions(sagaRepository);
    }
}

