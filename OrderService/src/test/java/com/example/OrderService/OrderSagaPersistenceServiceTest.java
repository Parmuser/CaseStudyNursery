package com.example.OrderService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.Repository.OrderSagaRepository;
import com.example.OrderService.ServiceImpl.OrderSagaPersistenceService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class OrderSagaPersistenceServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderSagaRepository sagaRepository;

    @InjectMocks
    private OrderSagaPersistenceService persistenceService;

    private Order order;

    @BeforeEach
    void setUp() {
        order = Order.builder()
                .id(100L)
                .plantId(10L)
                .customerEmail("customer@test.com")
                .quantity(2)
                .totalAmount(500.0)
                .build();
    }

    @Test
    void saveOrderAndCreateSaga_Success() {

        when(orderRepository.saveAndFlush(order))
                .thenReturn(order);

        when(sagaRepository.saveAndFlush(any(OrderSaga.class)))
                .thenAnswer(invocation -> {
                    OrderSaga saga = invocation.getArgument(0);
                    saga.setId(1L);
                    return saga;
                });

        Order result = persistenceService.saveOrderAndCreateSaga(order);

        assertNotNull(result);
        assertEquals(100L, result.getId());

        verify(orderRepository).saveAndFlush(order);

        verify(sagaRepository).saveAndFlush(
                argThat(saga ->
                        saga.getOrderId().equals(100L)
                        && saga.getStatus() == SagaStatus.STARTED
                        && saga.getRetryCount() == 0
                )
        );
    }

    @Test
    void saveOrderAndCreateSaga_NullOrder_ThrowsException() {

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> persistenceService.saveOrderAndCreateSaga(null)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());

        verifyNoInteractions(orderRepository, sagaRepository);
    }

 @Test
 void saveOrderAndCreateSaga_OrderSaveFails_ThrowsInternalServerError() {

     when(orderRepository.saveAndFlush(order))
             .thenThrow(new RuntimeException("Database unavailable"));

     OrderServiceException exception = assertThrows(
             OrderServiceException.class,
             () -> persistenceService.saveOrderAndCreateSaga(order)
     );

     assertEquals(
             HttpStatus.INTERNAL_SERVER_ERROR,
             exception.getStatus()
     );

     assertEquals(
             "Failed to save order and create Saga",
             exception.getMessage()
     );

     verify(orderRepository).saveAndFlush(order);
     verifyNoInteractions(sagaRepository);
 }

 @Test
 void saveOrderAndCreateSaga_SagaSaveFails_ThrowsInternalServerError() {

     when(orderRepository.saveAndFlush(order))
             .thenReturn(order);

     when(sagaRepository.saveAndFlush(any(OrderSaga.class)))
             .thenThrow(new RuntimeException("Saga database failure"));

     OrderServiceException exception = assertThrows(
             OrderServiceException.class,
             () -> persistenceService.saveOrderAndCreateSaga(order)
     );

     assertEquals(
             HttpStatus.INTERNAL_SERVER_ERROR,
             exception.getStatus()
     );

     assertEquals(
             "Failed to save order and create Saga",
             exception.getMessage()
     );

     verify(orderRepository).saveAndFlush(order);
     verify(sagaRepository).saveAndFlush(any(OrderSaga.class));
 }

    @Test
    void saveOrderAndCreateSaga_OrderServiceException_RethrowsException() {

        OrderServiceException originalException =
                new OrderServiceException(
                        "Custom persistence error",
                        HttpStatus.CONFLICT
                );

        when(orderRepository.saveAndFlush(order))
                .thenThrow(originalException);

        OrderServiceException exception = assertThrows(
                OrderServiceException.class,
                () -> persistenceService.saveOrderAndCreateSaga(order)
        );

        assertSame(originalException, exception);
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        verify(orderRepository).saveAndFlush(order);
        verifyNoInteractions(sagaRepository);
    }
}

