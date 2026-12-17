package com.example.PaymentService.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PaymentResponse {

    private Long paymentId;

    private String razorpayOrderId;

    private Long orderId;

    private Double amount;

    private String currency;
}
