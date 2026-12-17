package com.example.OrderService.Dto;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TrackingResponse {

    private Long trackingId;
    private Long orderId;
    private String currentStatus;
    private LocalDateTime estimatedDelivery;
    private String deliveryAddress;
    private String currentLocation;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
