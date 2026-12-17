
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SagaRecoveryService {

    private static final Logger logger =
            LoggerFactory.getLogger(SagaRecoveryService.class);

    private final OrderSagaRepository sagaRepository;
    private final OrderRepository orderRepository;
    private final OrderClientService orderClientService;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @Transactional
    public void recover(Long orderId) {

        if (orderId == null) {
            throw new OrderServiceException(
                    "Order ID cannot be null",
                    HttpStatus.BAD_REQUEST
            );
        }

        logger.info("Starting Saga recovery for orderId={}", orderId);

        OrderSaga saga = sagaRepository.findByOrderIdForUpdate(orderId)
                .orElse(null);

        if (saga == null) {
            logger.warn(
                    "Saga not found for orderId={}. Recovery skipped.",
                    orderId
            );
            return;
        }

        if (saga.getStatus() != SagaStatus.COMPENSATING) {
            logger.info(
                    "Saga for orderId={} is in status {}. Recovery skipped.",
                    orderId,
                    saga.getStatus()
            );
            return;
        }

        if (saga.getNextRetryAt() != null &&
                saga.getNextRetryAt().isAfter(LocalDateTime.now())) {

            logger.info(
                    "Recovery not due yet for orderId={}. Next retry at {}",
                    orderId,
                    saga.getNextRetryAt()
            );
            return;
        }

        try {

            logger.info(
                    "Checking payment status before compensation. orderId={}",
                    orderId
            );

            PaymentStatusResponse paymentResponse =
                    orderClientService.getPaymentStatus(
                            orderId,
                            internalServiceSecret
                    );

            if (paymentResponse == null ||
                    paymentResponse.getPaymentStatus() == null) {

                throw new OrderServiceException(
                        "Unable to determine payment status for order: " + orderId,
                        HttpStatus.SERVICE_UNAVAILABLE
                );
            }

            PaymentStatus paymentStatus =
                    paymentResponse.getPaymentStatus();

            logger.info(
                    "Payment status retrieved. orderId={}, paymentStatus={}",
                    orderId,
                    paymentStatus
            );

            if (paymentStatus == PaymentStatus.SUCCESS) {

                logger.warn(
                        "Payment is SUCCESS for orderId={}. Stock will NOT be released.",
                        orderId
                );

                saga.setFailureReason(
                        "Payment successful. Order confirmation must be retried."
                );

                saga.setNextRetryAt(
                        LocalDateTime.now().plusMinutes(1)
                );

                sagaRepository.save(saga);

                return;
            }

            if (paymentStatus == PaymentStatus.CREATED) {

                logger.warn(
                        "Payment is still CREATED for orderId={}. " +
                        "Requesting Payment Service to expire it.",
                        orderId
                );

                PaymentStatusResponse expiryResponse =
                        orderClientService.expirePayment(
                                orderId,
                                internalServiceSecret
                        );

                if (expiryResponse == null ||
                        expiryResponse.getPaymentStatus() == null) {

                    throw new OrderServiceException(
                            "Unable to confirm payment expiry for order: " + orderId,
                            HttpStatus.SERVICE_UNAVAILABLE
                    );
                }

                paymentStatus = expiryResponse.getPaymentStatus();

                logger.info(
                        "Payment expiry response received. orderId={}, status={}",
                        orderId,
                        paymentStatus
                );
                
                if (paymentStatus == PaymentStatus.SUCCESS) {

                    logger.warn(
                            "Payment became SUCCESS during expiry request. " +
                            "Stock will NOT be released. orderId={}",
                            orderId
                    );

                    saga.setFailureReason(
                            "Payment successful during expiry check. " +
                            "Order confirmation must be retried."
                    );

                    saga.setNextRetryAt(
                            LocalDateTime.now().plusMinutes(1)
                    );

                    sagaRepository.save(saga);

                    return;
                }

                if (paymentStatus == PaymentStatus.CREATED) {

                    throw new OrderServiceException(
                            "Payment is still CREATED after expiry request. OrderId: "
                                    + orderId,
                            HttpStatus.CONFLICT
                    );
                }
            }

            if (paymentStatus != PaymentStatus.FAILED &&
                    paymentStatus != PaymentStatus.EXPIRED) {

                throw new OrderServiceException(
                        "Unexpected payment status: " + paymentStatus,
                        HttpStatus.CONFLICT
                );
            }

            logger.info(
                    "Payment status is {} for orderId={}. Starting compensation.",
                    paymentStatus,
                    orderId
            );

            Order order = orderRepository.findWithItemsById(orderId)
                    .orElseThrow(() ->
                            new OrderServiceException(
                                    "Order not found for Saga: " + orderId,
                                    HttpStatus.NOT_FOUND
                            )
                    );

            List<ReservationRequest> reservations =
                    getOrderReservations(order);

            logger.info(
                    "Found {} stock reservation(s) for orderId={}",
                    reservations.size(),
                    orderId
            );

            for (ReservationRequest reservation : reservations) {

                logger.info(
                        "Releasing stock reservation. orderId={}, plantId={}, quantity={}",
                        reservation.getOrderId(),
                        reservation.getPlantId(),
                        reservation.getQuantity()
                );

                orderClientService.releaseReservation(
                        internalServiceSecret,
                        reservation
                );

                logger.info(
                        "Stock reservation released. orderId={}, plantId={}",
                        reservation.getOrderId(),
                        reservation.getPlantId()
                );
            }

            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);

            logger.info(
                    "Order status changed to CANCELLED. orderId={}",
                    orderId
            );

            saga.setStatus(SagaStatus.COMPENSATED);
            saga.setFailureReason(null);
            saga.setNextRetryAt(null);

            sagaRepository.save(saga);

            logger.info(
                    "Saga compensation COMPLETED successfully. orderId={}",
                    orderId
            );

        } catch (Exception ex) {

            logger.error(
                    "Saga compensation failed for orderId={}. Reason: {}",
                    orderId,
                    ex.getMessage(),
                    ex
            );

            saga.setStatus(SagaStatus.COMPENSATING);
            saga.setFailureReason(ex.getMessage());

            int retryCount = saga.getRetryCount() == null
                    ? 0
                    : saga.getRetryCount();

            saga.setRetryCount(retryCount + 1);

            saga.setNextRetryAt(
                    LocalDateTime.now().plusMinutes(1)
            );

            sagaRepository.save(saga);

            logger.warn(
                    "Saga recovery retry scheduled. orderId={}, retryCount={}, nextRetryAt={}",
                    orderId,
                    saga.getRetryCount(),
                    saga.getNextRetryAt()
            );
        }
    }

    private List<ReservationRequest> getOrderReservations(Order order) {

        List<ReservationRequest> reservations = new ArrayList<>();

        if (order.getItems() != null && !order.getItems().isEmpty()) {

            for (OrderItem item : order.getItems()) {

                reservations.add(
                        buildReservation(
                                order.getId(),
                                item.getPlantId(),
                                item.getQuantity()
                        )
                );
            }

        } else {

            reservations.add(
                    buildReservation(
                            order.getId(),
                            order.getPlantId(),
                            order.getQuantity()
                    )
            );
        }

        return reservations;
    }

    private ReservationRequest buildReservation(
            Long orderId,
            Long plantId,
            Integer quantity) {

        ReservationRequest request = new ReservationRequest();

        request.setOrderId(orderId);
        request.setPlantId(plantId);
        request.setQuantity(quantity);

        return request;
    }
}
