package com.example.OrderService.Dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateTrackingRequest {

    private Long orderId;

    private String deliveryAddress;
}