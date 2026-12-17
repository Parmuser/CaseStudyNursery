
package com.example.order_tracking.Controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.example.order_tracking.Config.InternalServiceConfig;
import com.example.order_tracking.CustomException.TrackingServiceException;
import com.example.order_tracking.Dto.AgentTrackingUpdateRequest;
import com.example.order_tracking.Dto.CreateTrackingRequest;
import com.example.order_tracking.Dto.TrackingResponse;
import com.example.order_tracking.Dto.UpdateTrackingRequest;
import com.example.order_tracking.Service.TrackingService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/tracking")
@RequiredArgsConstructor
public class TrackingController {

    private final TrackingService trackingService;

    private final InternalServiceConfig internalServiceConfig;

    @PostMapping("/internal/orders")
    public ResponseEntity<TrackingResponse> createTracking(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @Valid @RequestBody CreateTrackingRequest request) {

        Long orderId = request.getOrderId();

        log.info("Received CREATE tracking request for orderId: {}", orderId);

        try {
            internalServiceConfig.validate(secret);

            log.debug(
                    "Internal service credentials validated for CREATE tracking. Order ID: {}",
                    orderId
            );

            TrackingResponse response =
                    trackingService.createTracking(request);

            log.info(
                    "Tracking created successfully for orderId: {}",
                    orderId
            );

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(response);

        } catch (TrackingServiceException ex) {
            log.warn(
                    "Tracking creation failed for orderId: {}. Reason: {}",
                    orderId,
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Unexpected error while creating tracking for orderId: {}",
                    orderId,
                    ex
            );

            throw ex;
        }
    }

    @PutMapping("/internal/orders/{orderId}")
    public ResponseEntity<TrackingResponse> updateTracking(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateTrackingRequest request) {

        log.info(
                "Received internal UPDATE tracking request for orderId: {}, status: {}",
                orderId,
                request.getStatus()
        );

        try {
            internalServiceConfig.validate(secret);

            TrackingResponse response =
                    trackingService.updateTracking(orderId, request);

            log.info(
                    "Internal tracking update completed for orderId: {}",
                    orderId
            );

            return ResponseEntity.ok(response);

        } catch (TrackingServiceException ex) {
            log.warn(
                    "Internal tracking update failed for orderId: {}. Reason: {}",
                    orderId,
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Unexpected error while updating tracking for orderId: {}",
                    orderId,
                    ex
            );

            throw ex;
        }
    }

    @PreAuthorize("hasRole('Admin')")
    @PutMapping("/admin/orders/{orderId}")
    public ResponseEntity<TrackingResponse> updateTrackingByAdmin(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateTrackingRequest request) {

        log.info(
                "Admin requested tracking update. OrderId={}, Status={}",
                orderId,
                request.getStatus()
        );

        try {
            TrackingResponse response =
                    trackingService.updateTracking(orderId, request);

            log.info(
                    "Admin successfully updated tracking for orderId: {}",
                    orderId
            );

            return ResponseEntity.ok(response);

        } catch (TrackingServiceException ex) {
            log.warn(
                    "Admin tracking update failed. OrderId={}, Reason={}",
                    orderId,
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Unexpected error during admin tracking update. OrderId={}",
                    orderId,
                    ex
            );

            throw ex;
        }
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<TrackingResponse> getTracking(
            @PathVariable Long orderId) {

        log.info(
                "Received GET tracking request for orderId: {}",
                orderId
        );

        try {
            TrackingResponse response =
                    trackingService.getTrackingByOrderId(orderId);

            log.info(
                    "Successfully returned tracking details for orderId: {}",
                    orderId
            );

            return ResponseEntity.ok(response);

        } catch (TrackingServiceException ex) {
            log.warn(
                    "Tracking retrieval failed for orderId: {}. Reason: {}",
                    orderId,
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Unexpected error while retrieving tracking for orderId: {}",
                    orderId,
                    ex
            );

            throw ex;
        }
    }

    @PreAuthorize("hasRole('Delivery_Agent')")
    @PutMapping("/agent/orders/{orderId}")
    public ResponseEntity<TrackingResponse> updateTrackingByAgent(
            @PathVariable Long orderId,
            @Valid @RequestBody AgentTrackingUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info(
                "Delivery agent requested tracking update. OrderId={}, Status={}",
                orderId,
                request.getStatus()
        );

        try {
            TrackingResponse response =
                    trackingService.updateTrackingByAgent(
                            orderId,
                            request,
                            jwt
                    );

            log.info(
                    "Delivery agent successfully updated tracking for orderId: {}",
                    orderId
            );

            return ResponseEntity.ok(response);

        } catch (TrackingServiceException ex) {
            log.warn(
                    "Delivery agent tracking update failed. OrderId={}, Reason={}",
                    orderId,
                    ex.getMessage()
            );
            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Unexpected error during agent tracking update. OrderId={}",
                    orderId,
                    ex
            );
            throw ex;
        }
    }

}
