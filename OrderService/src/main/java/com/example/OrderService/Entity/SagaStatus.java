package com.example.OrderService.Entity;


public enum SagaStatus {
    STARTED,
    STOCK_RESERVED,
    PAYMENT_PENDING,
    COMPLETED,
    COMPENSATING,
    COMPENSATED,
    FAILED
}