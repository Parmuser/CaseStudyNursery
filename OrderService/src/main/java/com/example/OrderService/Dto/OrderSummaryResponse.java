package com.example.OrderService.Dto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class OrderSummaryResponse {

    private long totalOrders;
    private long pendingOrders;
}