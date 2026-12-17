package com.example.OrderService.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItemResponse {

    private Long id;

    private Long plantId;

    private String plantName;

    private String imageUrl;

    private Double unitPrice;

    private Integer quantity;

    private Double subtotal;
}
