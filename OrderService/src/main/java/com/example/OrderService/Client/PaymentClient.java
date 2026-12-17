
package com.example.OrderService.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import com.example.OrderService.Dto.PaymentStatusResponse;

@FeignClient(
        name = "PaymentService",
        url = "${payment.service.url}"
)
public interface PaymentClient {

    @GetMapping("/payments/internal/orders/{orderId}/status")
    PaymentStatusResponse getPaymentStatus(
            @PathVariable("orderId") Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret
    );

    @PostMapping("/payments/internal/orders/{orderId}/expire")
    PaymentStatusResponse expirePayment(
            @PathVariable("orderId") Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret
    );
}
