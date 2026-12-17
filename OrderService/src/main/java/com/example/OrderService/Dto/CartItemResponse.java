package com.example.OrderService.Dto;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CartItemResponse {

    private Long plantId;
    private String plantName;
    private String imageUrl;
    private Double price;
    private Integer stock;
    private Integer quantity;
    private Double subtotal;
}