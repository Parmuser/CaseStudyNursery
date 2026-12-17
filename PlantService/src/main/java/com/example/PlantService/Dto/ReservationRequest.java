package com.example.PlantService.Dto;


import lombok.Data;

@Data
public class ReservationRequest {

    private Long orderId;
    private Long plantId;
    private Integer quantity;
}