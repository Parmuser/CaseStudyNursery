package com.example.PaymentService.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "OrderService", url = "${order.service.url}")
public interface OrderClient {

    @PutMapping("/orders/confirm/{id}")
    void confirmOrder(
            @PathVariable("id") Long id,
            @RequestHeader("Authorization") String token);

    @PutMapping("/orders/cancel/{id}")
    void cancelOrder(
            @PathVariable("id") Long id,
            @RequestHeader("Authorization") String token);
    
    @PutMapping("/orders/internal/payment-failure/{orderId}")
    void schedulePaymentFailureCompensation(
            @PathVariable("orderId") Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret);
}