package com.example.PlantService.Dto;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class PlantRequest {

    @NotBlank
    private String plantName;

    @NotBlank
    private String category;

    @NotNull
    private Double price;

    @NotNull
    private Integer stock;

    private String description;

    private String imageUrl;
}

