package com.example.order_tracking.Dto;
import com.example.order_tracking.Entity.TrackingStatus;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AgentTrackingUpdateRequest {

    @NotNull(message = "Tracking status is required")
    private TrackingStatus status;
}

