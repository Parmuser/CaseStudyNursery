package com.example.PlantService.Dto;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PlantResponse {

    private Long id;

    private String plantName;

    private String category;

    private Double price;

    private Integer stock;

    private String description;

    private String imageUrl;
}
