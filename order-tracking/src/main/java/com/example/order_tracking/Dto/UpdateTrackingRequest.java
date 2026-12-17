package com.example.order_tracking.Dto;


import java.time.LocalDateTime;

import com.example.order_tracking.Entity.TrackingStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTrackingRequest {

    @NotNull
    private TrackingStatus status;

    @Size(max = 500)
    private String description;

    private String location;

    private LocalDateTime estimatedDelivery;
}
