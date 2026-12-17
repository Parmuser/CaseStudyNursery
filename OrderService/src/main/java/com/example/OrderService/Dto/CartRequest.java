package com.example.OrderService.Dto;

import lombok.Data;

@Data
public class CartRequest {

    private Long plantId;
    private Integer quantity;
}