package com.example.OrderService.Dto;

import com.example.OrderService.Entity.PaymentStatus;

import lombok.Data;

@Data
public class PaymentStatusResponse {
    private Long orderId;
    private PaymentStatus paymentStatus;
}
