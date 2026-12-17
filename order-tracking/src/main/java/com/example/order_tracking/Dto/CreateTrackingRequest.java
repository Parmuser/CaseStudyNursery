package com.example.order_tracking.Dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateTrackingRequest {

    @NotNull
    private Long orderId;

    private String deliveryAddress;
}