package com.example.order_tracking.Dto;


import java.time.LocalDateTime;

import com.example.order_tracking.Entity.TrackingStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TrackingEventResponse {

    private Long id;
    private TrackingStatus status;
    private String description;
    private String location;
    private LocalDateTime eventTime;
}
