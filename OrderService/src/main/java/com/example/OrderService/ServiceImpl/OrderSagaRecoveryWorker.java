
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
public class OrderSagaRecoveryWorker {

    private static final Logger logger =
            LoggerFactory.getLogger(OrderSagaRecoveryWorker.class);

    private final OrderSagaRepository sagaRepository;
    private final SagaRecoveryService sagaRecoveryService;

    @Scheduled(fixedDelay = 30000)
    public void recoverFailedCompensations() {

        logger.info("Starting Saga compensation recovery worker.");

        try {
            List<OrderSaga> pendingSagas =
                    sagaRepository.findByStatusInAndNextRetryAtLessThanEqual(
                            List.of(SagaStatus.COMPENSATING),
                            LocalDateTime.now());

            if (pendingSagas.isEmpty()) {
                logger.debug("No pending Saga compensations found.");
                return;
            }

            logger.info(
                    "Found {} pending Saga compensations.",
                    pendingSagas.size()
            );

            for (OrderSaga saga : pendingSagas) {

                try {
                    logger.info(
                            "Starting Saga recovery for orderId={}",
                            saga.getOrderId()
                    );

                    sagaRecoveryService.recover(saga.getOrderId());

                    logger.info(
                            "Saga recovery process completed for orderId={}",
                            saga.getOrderId()
                    );

                } catch (Exception ex) {

                    logger.error(
                            "Unexpected recovery error for orderId={}",
                            saga.getOrderId(),
                            ex
                    );
                }
            }

            logger.info("Saga compensation recovery worker completed.");

        } catch (Exception ex) {

            logger.error(
                    "Failed to execute Saga compensation recovery worker.",
                    ex
            );
        }
    }
}
