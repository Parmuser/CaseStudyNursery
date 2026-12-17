package com.example.PaymentService.Dto;

import com.example.PaymentService.Entity.PaymentStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentStatusResponse {
    private Long orderId;
    private PaymentStatus paymentStatus;
}
