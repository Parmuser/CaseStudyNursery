package com.example.OrderService.Dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CartResponse {

    private Long cartId;
    private String customerEmail;
    private List<CartItemResponse> items;
    private Double totalAmount;
}
