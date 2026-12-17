package com.example.order_tracking.Service;

import org.springframework.security.oauth2.jwt.Jwt;

import com.example.order_tracking.Dto.AgentTrackingUpdateRequest;
import com.example.order_tracking.Dto.CreateTrackingRequest;
import com.example.order_tracking.Dto.TrackingResponse;
import com.example.order_tracking.Dto.UpdateTrackingRequest;

public interface TrackingService {

    TrackingResponse createTracking(CreateTrackingRequest request);

    TrackingResponse updateTracking(
            Long orderId,
            UpdateTrackingRequest request
    );
    
    TrackingResponse updateTrackingByAgent(
            Long orderId,
            AgentTrackingUpdateRequest request,
            Jwt jwt
    );

    TrackingResponse getTrackingByOrderId(Long orderId);
}

