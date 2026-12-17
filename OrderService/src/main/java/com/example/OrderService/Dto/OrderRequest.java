package com.example.OrderService.Dto;

import lombok.Data;

@Data
public class OrderRequest {

    private Long plantId;

    private Integer quantity;
}
