package com.example.PaymentService.Dto;

import lombok.Data;

@Data
public class PaymentRequest {

    private Long orderId;

    private Double amount;
}
