package com.example.order_tracking.Dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.order_tracking.Entity.TrackingStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TrackingResponse {

    private Long trackingId;
    private Long orderId;
    private TrackingStatus currentStatus;
    private LocalDateTime estimatedDelivery;
    private String deliveryAddress;
    private String currentLocation;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<TrackingEventResponse> history;
}

