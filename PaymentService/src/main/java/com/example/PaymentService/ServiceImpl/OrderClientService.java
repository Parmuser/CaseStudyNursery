
package com.example.PaymentService.ServiceImpl;

import org.springframework.stereotype.Service;

import com.example.PaymentService.Client.OrderClient;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderClientService {

    private final OrderClient orderClient;

    @CircuitBreaker(
        name = "orderService",
        fallbackMethod = "confirmOrderFallback"
    )
    public void confirmOrder(Long orderId, String token) {
        orderClient.confirmOrder(orderId, token);
    }

    public void confirmOrderFallback(
            Long orderId,
            String token,
            Throwable exception) {

        log.error("Order confirmation failed. OrderId={}, Reason={}",
                orderId, exception.getMessage());

        throw new IllegalStateException(
                "Order Service is temporarily unavailable. Confirmation will need to be retried.",
                exception
        );
    }

    @CircuitBreaker(
        name = "orderService",
        fallbackMethod = "cancelOrderFallback"
    )
    public void cancelOrder(Long orderId, String token) {
        orderClient.cancelOrder(orderId, token);
    }

    public void cancelOrderFallback(
            Long orderId,
            String token,
            Throwable exception) {

        log.error("Order cancellation failed. OrderId={}, Reason={}",
                orderId, exception.getMessage());

        throw new IllegalStateException(
                "Order Service is temporarily unavailable. Cancellation will need to be retried.",
                exception
        );
    }

    @CircuitBreaker(
        name = "orderService",
        fallbackMethod = "scheduleCompensationFallback"
    )
    public void schedulePaymentFailureCompensation(
            Long orderId,
            String secret) {

        orderClient.schedulePaymentFailureCompensation(orderId, secret);
    }

    public void scheduleCompensationFallback(
            Long orderId,
            String secret,
            Throwable exception) {

        log.error("Payment compensation scheduling failed. OrderId={}, Reason={}",
                orderId, exception.getMessage());

        throw new IllegalStateException(
                "Order Service is temporarily unavailable. Compensation scheduling failed.",
                exception
        );
    }
}
