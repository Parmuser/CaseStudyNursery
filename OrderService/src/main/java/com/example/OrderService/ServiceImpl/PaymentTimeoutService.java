
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.PaymentStatusResponse;
import com.example.OrderService.Entity.PaymentStatus;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentTimeoutService {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentTimeoutService.class);

    private final OrderSagaRepository sagaRepository;
    private final OrderClientService orderClientService;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @Transactional
    public void processTimeout(Long orderId) {

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        try {
            logger.info(
                    "Processing payment timeout for orderId={}",
                    orderId
            );

            var saga = sagaRepository.findByOrderIdForUpdate(orderId)
                    .orElse(null);

            if (saga == null) {
                logger.warn(
                        "No Saga found for orderId={}. Timeout processing skipped.",
                        orderId
                );
                return;
            }

            logger.info(
                    "Saga found. orderId={}, sagaStatus={}, createdAt={}",
                    orderId,
                    saga.getStatus(),
                    saga.getCreatedAt()
            );

            if (saga.getStatus() != SagaStatus.PAYMENT_PENDING) {
                logger.info(
                        "OrderId={} is not PAYMENT_PENDING. Current status={}. Skipping timeout.",
                        orderId,
                        saga.getStatus()
                );
                return;
            }

            LocalDateTime cutoff =
                    LocalDateTime.now().minusMinutes(2);

            if (saga.getCreatedAt() == null ||
                    saga.getCreatedAt().isAfter(cutoff)) {

                logger.info(
                        "Payment timeout not reached for orderId={}. CreatedAt={}, cutoff={}",
                        orderId,
                        saga.getCreatedAt(),
                        cutoff
                );
                return;
            }

            logger.warn(
                    "Payment timeout reached for orderId={}. Checking Payment Service.",
                    orderId
            );

            PaymentStatusResponse response =
                    orderClientService.getPaymentStatus(
                            orderId,
                            internalServiceSecret
                    );

            if (response == null) {
                logger.error(
                        "Payment Service returned null response for orderId={}.",
                        orderId
                );
                return;
            }

            PaymentStatus status = response.getPaymentStatus();

            logger.info(
                    "Payment status retrieved for orderId={}: {}",
                    orderId,
                    status
            );


if (status == PaymentStatus.SUCCESS ||
        status == PaymentStatus.REFUNDED) {

    logger.info(
            "OrderId={} has payment status {}. Compensation will NOT be triggered.",
            orderId,
            status
    );

    return;
}

if (status == null) {

    logger.warn(
            "Payment status is unknown for orderId={}. " +
            "Compensation will not be triggered.",
            orderId
    );

    return;
}

if (status == PaymentStatus.CREATED ||
        status == PaymentStatus.FAILED ||
        status == PaymentStatus.EXPIRED) {

    logger.warn(
            "Payment status {} for orderId={}. Triggering Saga compensation.",
            status,
            orderId
    );

    saga.setStatus(SagaStatus.COMPENSATING);

    saga.setFailureReason(
            "Payment was not completed within 2 minutes"
    );

    saga.setRetryCount(
            saga.getRetryCount() == null
                    ? 1
                    : saga.getRetryCount() + 1
    );

    saga.setNextRetryAt(LocalDateTime.now());

    sagaRepository.save(saga);

    logger.warn(
            "Saga moved to COMPENSATING. orderId={}, retryCount={}, nextRetryAt={}",
            orderId,
            saga.getRetryCount(),
            saga.getNextRetryAt()
    );


            } else {
                logger.warn(
                        "Unhandled payment status {} for orderId={}. No compensation triggered.",
                        status,
                        orderId
                );
            }

        } catch (OrderServiceException exception) {
            throw exception;

        } catch (RuntimeException exception) {

            logger.error(
                    "Unexpected error while processing payment timeout for orderId={}",
                    orderId,
                    exception
            );

            throw new OrderServiceException(
                    "Failed to process payment timeout for orderId: " + orderId,
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }
}
