package com.example.OrderService.Dto;


import java.time.LocalDateTime;


import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTrackingRequest {

    @NotNull
    private String status;

    @Size(max = 500)
    private String description;

    private String location;

    private LocalDateTime estimatedDelivery;
}

