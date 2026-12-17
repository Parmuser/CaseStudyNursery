package com.example.OrderService.Dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.OrderService.Entity.OrderStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderResponse {

    private Long id;

    private Long plantId;

    private String customerEmail;

    private Integer quantity;

    private Double totalAmount;

    private OrderStatus status;

    private LocalDateTime orderDate;

    private List<OrderItemResponse> items;
    private Long deliveryAgentId;
    private String cancellationMessage;
}

