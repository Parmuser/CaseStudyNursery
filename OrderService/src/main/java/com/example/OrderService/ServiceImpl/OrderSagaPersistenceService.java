
package com.example.OrderService.ServiceImpl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.Repository.OrderSagaRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrderSagaPersistenceService {

    private static final Logger logger =
            LoggerFactory.getLogger(OrderSagaPersistenceService.class);

    private final OrderRepository orderRepository;
    private final OrderSagaRepository sagaRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Order saveOrderAndCreateSaga(Order order) {

        if (order == null) {
            throw new OrderServiceException(
                    "Order cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        try {
            logger.info(
                    "Starting independent transaction to save order and create Saga. Customer={}",
                    order.getCustomerEmail()
            );

            Order savedOrder = orderRepository.saveAndFlush(order);

            logger.info(
                    "Order saved successfully. OrderId={}, OrderStatus={}",
                    savedOrder.getId(),
                    savedOrder.getStatus()
            );

            OrderSaga saga = OrderSaga.builder()
                    .orderId(savedOrder.getId())
                    .status(SagaStatus.STARTED)
                    .retryCount(0)
                    .build();

            logger.info(
                    "Creating Saga for orderId={}. InitialStatus={}",
                    savedOrder.getId(),
                    SagaStatus.STARTED
            );

            sagaRepository.saveAndFlush(saga);

            logger.info(
                    "Saga created successfully. OrderId={}, SagaStatus={}, RetryCount={}",
                    savedOrder.getId(),
                    saga.getStatus(),
                    saga.getRetryCount()
            );

            logger.info(
                    "Order and Saga persistence completed successfully. OrderId={}",
                    savedOrder.getId()
            );

            return savedOrder;

        } catch (OrderServiceException exception) {
            throw exception;

        } catch (RuntimeException exception) {

            logger.error(
                    "Failed to save order and create Saga. Customer={}",
                    order.getCustomerEmail(),
                    exception
            );

            throw new OrderServiceException(
                    "Failed to save order and create Saga",
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }
}
