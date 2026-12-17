
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SagaTrackingService {

    private static final Logger logger =
            LoggerFactory.getLogger(SagaTrackingService.class);

    private final OrderSagaRepository sagaRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OrderSaga createSaga(Long orderId) {

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        logger.info("Creating new Saga for orderId={}", orderId);

        OrderSaga saga = OrderSaga.builder()
                .orderId(orderId)
                .status(SagaStatus.STARTED)
                .retryCount(0)
                .build();

        OrderSaga savedSaga = sagaRepository.saveAndFlush(saga);

        logger.info(
                "Saga created successfully. orderId={}, sagaId={}, status={}, retryCount={}",
                orderId,
                savedSaga.getId(),
                savedSaga.getStatus(),
                savedSaga.getRetryCount()
        );

        return savedSaga;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateStatus(Long orderId, SagaStatus status) {

        if (status == null) {
            throw new OrderServiceException(
                    "Saga status cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        logger.info(
                "Updating Saga status. orderId={}, newStatus={}",
                orderId,
                status
        );

        OrderSaga saga = getSaga(orderId);

        SagaStatus previousStatus = saga.getStatus();

        saga.setStatus(status);
        saga.setFailureReason(null);
        saga.setNextRetryAt(null);

        sagaRepository.save(saga);

        logger.info(
                "Saga status updated. orderId={}, previousStatus={}, newStatus={}",
                orderId,
                previousStatus,
                status
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void scheduleCompensation(Long orderId, String reason) {

        logger.warn(
                "Scheduling Saga compensation. orderId={}, reason={}",
                orderId,
                reason
        );

        OrderSaga saga = getSaga(orderId);

        SagaStatus previousStatus = saga.getStatus();

        saga.setStatus(SagaStatus.COMPENSATING);
        saga.setFailureReason(reason);

        saga.setRetryCount(
                saga.getRetryCount() == null
                        ? 1
                        : saga.getRetryCount() + 1
        );

        saga.setNextRetryAt(
                LocalDateTime.now().plusMinutes(1)
        );

        sagaRepository.save(saga);

        logger.warn(
                "Saga moved to COMPENSATING. orderId={}, previousStatus={}, retryCount={}, nextRetryAt={}",
                orderId,
                previousStatus,
                saga.getRetryCount(),
                saga.getNextRetryAt()
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long orderId, String reason) {

        logger.error(
                "Recording Saga failure. orderId={}, reason={}",
                orderId,
                reason
        );

        scheduleCompensation(orderId, reason);
    }

    private OrderSaga getSaga(Long orderId) {

        logger.debug("Fetching Saga for orderId={}", orderId);

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        return sagaRepository.findByOrderId(orderId)
                .orElseThrow(() -> {
                    logger.error(
                            "Saga not found for orderId={}",
                            orderId
                    );

                    return new OrderServiceException(
                            "Saga not found for order: " + orderId,
                            HttpStatus.NOT_FOUND
                    );
                });
    }
}
