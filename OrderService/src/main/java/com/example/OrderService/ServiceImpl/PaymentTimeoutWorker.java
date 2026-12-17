
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.OrderService.Entity.OrderSaga;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Repository.OrderSagaRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PaymentTimeoutWorker {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentTimeoutWorker.class);

    private final OrderSagaRepository sagaRepository;
    private final PaymentTimeoutService paymentTimeoutService;

    @Scheduled(fixedDelay = 60000)
    public void checkPaymentTimeouts() {

        logger.info("Starting payment timeout worker.");

        try {
            LocalDateTime cutoff =
                    LocalDateTime.now().minusMinutes(2);

            List<OrderSaga> pendingSagas =
                    sagaRepository.findByStatusAndCreatedAtLessThanEqual(
                            SagaStatus.PAYMENT_PENDING,
                            cutoff
                    );

            if (pendingSagas.isEmpty()) {
                logger.debug("No expired payment timeouts found.");
                return;
            }

            logger.info(
                    "Found {} orders requiring payment timeout checks.",
                    pendingSagas.size()
            );

            for (OrderSaga saga : pendingSagas) {

                try {
                    logger.info(
                            "Checking payment timeout for orderId={}",
                            saga.getOrderId()
                    );

                    paymentTimeoutService.processTimeout(
                            saga.getOrderId()
                    );

                    logger.info(
                            "Payment timeout check completed for orderId={}",
                            saga.getOrderId()
                    );

                } catch (Exception ex) {

                    logger.error(
                            "Payment timeout processing failed for orderId={}",
                            saga.getOrderId(),
                            ex
                    );
                }
            }

            logger.info("Payment timeout worker completed.");

        } catch (Exception ex) {

            logger.error(
                    "Unexpected error while executing payment timeout worker.",
                    ex
            );
        }
    }
}
