package com.example.OrderService.Dto;

import lombok.Data;

@Data
public class PlantResponse {

    private Long id;
    private String plantName;
    private String category;
    private Double price;
    private Integer stock;
    private String description;
    private String imageUrl;
}