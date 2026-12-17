package com.example.order_tracking.ServiceImpl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.order_tracking.Client.OrderServiceClient;
import com.example.order_tracking.CustomException.TrackingServiceException;
import com.example.order_tracking.Dto.AgentTrackingUpdateRequest;
import com.example.order_tracking.Dto.AssignedOrderResponse;
import com.example.order_tracking.Dto.CreateTrackingRequest;
import com.example.order_tracking.Dto.TrackingEventResponse;
import com.example.order_tracking.Dto.TrackingResponse;
import com.example.order_tracking.Dto.UpdateTrackingRequest;
import com.example.order_tracking.Entity.OrderTracking;
import com.example.order_tracking.Entity.TrackingEvent;
import com.example.order_tracking.Entity.TrackingStatus;
import com.example.order_tracking.Repository.OrderTrackingRepository;
import com.example.order_tracking.Repository.TrackingEventRepository;
import com.example.order_tracking.Service.TrackingService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrackingServiceImpl implements TrackingService {

    private final OrderTrackingRepository trackingRepo;
    private final TrackingEventRepository eventRepo;
    private final OrderServiceClient orderServiceClient;

    @Override
    @Transactional
    public TrackingResponse createTracking(CreateTrackingRequest request) {

        Long orderId = request.getOrderId();

        log.info("Creating tracking for orderId: {}", orderId);

        try {
            if (trackingRepo.existsByOrderId(orderId)) {

                log.info(
                        "Tracking already exists for orderId: {}",
                        orderId
                );

                return getTrackingByOrderId(orderId);
            }

            OrderTracking tracking = OrderTracking.builder()
                    .orderId(orderId)
                    .deliveryAddress(request.getDeliveryAddress())
                    .currentStatus(TrackingStatus.ORDER_PLACED)
                    .estimatedDelivery(LocalDateTime.now().plusDays(1))
                    .build();

            tracking = trackingRepo.save(tracking);

            log.info(
                    "OrderTracking saved successfully. Tracking ID: {}",
                    tracking.getId()
            );

            TrackingEvent event = TrackingEvent.builder()
                    .tracking(tracking)
                    .status(TrackingStatus.ORDER_PLACED)
                    .description("Your order has been placed successfully.")
                    .build();

            eventRepo.save(event);

            log.info(
                    "Initial tracking event saved for orderId: {}",
                    orderId
            );

            TrackingResponse response = buildResponse(tracking);

            log.info(
                    "Tracking created successfully for orderId: {}",
                    orderId
            );

            return response;

        } catch (TrackingServiceException ex) {
            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Error creating tracking for orderId: {}",
                    orderId,
                    ex
            );

            throw new TrackingServiceException(
                    "Unable to create tracking for order: " + orderId,
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    @Override
    @Transactional
    public TrackingResponse updateTracking(
            Long orderId,
            UpdateTrackingRequest request) {

        log.info("Updating tracking for orderId: {}", orderId);

        try {
            OrderTracking tracking = trackingRepo.findByOrderId(orderId)
                    .orElseThrow(() -> {
                        log.warn(
                                "Tracking not found for orderId: {}",
                                orderId
                        );

                        return new TrackingServiceException(
                                "Tracking not found for order: " + orderId,
                                HttpStatus.NOT_FOUND
                        );
                    });

            TrackingStatus currentStatus = tracking.getCurrentStatus();
            TrackingStatus newStatus = request.getStatus();

            log.info(
                    "Current status: {}, Requested status: {}",
                    currentStatus,
                    newStatus
            );

            if (currentStatus == TrackingStatus.DELIVERED
                    || currentStatus == TrackingStatus.CANCELLED) {

                log.warn(
                        "Cannot update tracking for orderId: {} because it is already {}",
                        orderId,
                        currentStatus
                );

                throw new TrackingServiceException(
                        "Tracking cannot be updated after " + currentStatus,
                        HttpStatus.CONFLICT
                );
            }

            if (newStatus == null) {

                log.warn(
                        "New tracking status is null for orderId: {}",
                        orderId
                );

                throw new TrackingServiceException(
                        "Tracking status is required",
                        HttpStatus.BAD_REQUEST
                );
            }

            tracking.setCurrentStatus(newStatus);

            if (request.getLocation() != null) {
                tracking.setCurrentLocation(request.getLocation());
            }

            if (request.getEstimatedDelivery() != null) {
                tracking.setEstimatedDelivery(
                        request.getEstimatedDelivery()
                );
            }

            trackingRepo.save(tracking);

            log.info(
                    "Tracking record updated for orderId: {}",
                    orderId
            );

            TrackingEvent event = TrackingEvent.builder()
                    .tracking(tracking)
                    .status(newStatus)
                    .description(request.getDescription())
                    .location(request.getLocation())
                    .build();

            eventRepo.save(event);

            log.info(
                    "Tracking event saved for orderId: {}",
                    orderId
            );

            TrackingResponse response = buildResponse(tracking);

            log.info(
                    "Tracking updated successfully for orderId: {}",
                    orderId
            );

            return response;

        } catch (TrackingServiceException ex) {
            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Error updating tracking for orderId: {}",
                    orderId,
                    ex
            );

            throw new TrackingServiceException(
                    "Unable to update tracking for order: " + orderId,
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public TrackingResponse getTrackingByOrderId(Long orderId) {

        log.info(
                "Fetching tracking details for orderId: {}",
                orderId
        );

        try {
            OrderTracking tracking = trackingRepo.findByOrderId(orderId)
                    .orElseThrow(() -> {
                        log.warn(
                                "Tracking not found for orderId: {}",
                                orderId
                        );

                        return new TrackingServiceException(
                                "Tracking not found for order: " + orderId,
                                HttpStatus.NOT_FOUND
                        );
                    });

            log.info(
                    "Tracking record found. Tracking ID: {}",
                    tracking.getId()
            );

            TrackingResponse response = buildResponse(tracking);

            log.info(
                    "Tracking details retrieved successfully for orderId: {}",
                    orderId
            );

            return response;

        } catch (TrackingServiceException ex) {
            throw ex;

        } catch (Exception ex) {
            log.error(
                    "Error fetching tracking details for orderId: {}",
                    orderId,
                    ex
            );

            throw new TrackingServiceException(
                    "Unable to retrieve tracking details for order: " + orderId,
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    private TrackingResponse buildResponse(OrderTracking tracking) {

        log.debug(
                "Building tracking response for orderId: {}",
                tracking.getOrderId()
        );

        List<TrackingEventResponse> history =
                eventRepo.findByTrackingOrderByEventTimeAsc(tracking)
                        .stream()
                        .map(event -> TrackingEventResponse.builder()
                                .id(event.getId())
                                .status(event.getStatus())
                                .description(event.getDescription())
                                .location(event.getLocation())
                                .eventTime(event.getEventTime())
                                .build())
                        .toList();

        log.debug(
                "Retrieved {} tracking events for orderId: {}",
                history.size(),
                tracking.getOrderId()
        );

        return TrackingResponse.builder()
                .trackingId(tracking.getId())
                .orderId(tracking.getOrderId())
                .currentStatus(tracking.getCurrentStatus())
                .deliveryAddress(tracking.getDeliveryAddress())
                .estimatedDelivery(tracking.getEstimatedDelivery())
                .currentLocation(tracking.getCurrentLocation())
                .createdAt(tracking.getCreatedAt())
                .updatedAt(tracking.getUpdatedAt())
                .history(history)
                .build();
    }
    

@Override
@Transactional
public TrackingResponse updateTrackingByAgent(
        Long orderId,
        AgentTrackingUpdateRequest request,
        Jwt jwt) {

    log.info("Delivery agent updating tracking for orderId: {}", orderId);

    try {

        if (jwt == null) {
            throw new TrackingServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String role = jwt.getClaimAsString("role");

        if (!"Delivery_Agent".equals(role)) {
            throw new TrackingServiceException(
                    "Only delivery agents can update tracking",
                    HttpStatus.FORBIDDEN
            );
        }

        TrackingStatus newStatus = request.getStatus();

        if (newStatus == null) {
            throw new TrackingServiceException(
                    "Tracking status is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (newStatus != TrackingStatus.OUT_FOR_DELIVERY
                && newStatus != TrackingStatus.DELIVERED) {

            throw new TrackingServiceException(
                    "Delivery agents can only update status to "
                            + "OUT_FOR_DELIVERY or DELIVERED",
                    HttpStatus.FORBIDDEN
            );
        }

        String token = "Bearer " + jwt.getTokenValue();

        List<AssignedOrderResponse> assignedOrders =
                orderServiceClient.getMyAssignedOrders(token);

        boolean assignedToAgent = assignedOrders.stream()
                .anyMatch(order ->
                        order.getId() != null
                                && order.getId().equals(orderId)
                );

        if (!assignedToAgent) {
            throw new TrackingServiceException(
                    "This order is not assigned to you",
                    HttpStatus.FORBIDDEN
            );
        }

        OrderTracking tracking = trackingRepo.findByOrderId(orderId)
                .orElseThrow(() -> new TrackingServiceException(
                        "Tracking not found for order: " + orderId,
                        HttpStatus.NOT_FOUND
                ));

        TrackingStatus currentStatus = tracking.getCurrentStatus();

        log.info(
                "Current status: {}, Requested status: {}",
                currentStatus,
                newStatus
        );

        boolean validTransition =
                (currentStatus == TrackingStatus.SHIPPED
                        && newStatus == TrackingStatus.OUT_FOR_DELIVERY)
                || (currentStatus == TrackingStatus.OUT_FOR_DELIVERY
                        && newStatus == TrackingStatus.DELIVERED);

        if (!validTransition) {
            throw new TrackingServiceException(
                    "Invalid tracking transition from "
                            + currentStatus + " to " + newStatus,
                    HttpStatus.CONFLICT
            );
        }

        tracking.setCurrentStatus(newStatus);

        trackingRepo.save(tracking);

        String description =
                newStatus == TrackingStatus.OUT_FOR_DELIVERY
                        ? "Your order is out for delivery."
                        : "Your order has been delivered successfully.";

        TrackingEvent event = TrackingEvent.builder()
                .tracking(tracking)
                .status(newStatus)
                .description(description)
                .build();

        eventRepo.save(event);

        log.info(
                "Delivery agent successfully updated tracking for orderId: {}",
                orderId
        );

        return buildResponse(tracking);

    } catch (TrackingServiceException ex) {
        throw ex;

    } catch (Exception ex) {
        log.error(
                "Error updating tracking by delivery agent for orderId: {}",
                orderId,
                ex
        );

        throw new TrackingServiceException(
                "Unable to update tracking for order: " + orderId,
                HttpStatus.INTERNAL_SERVER_ERROR,
                ex
        );
    }
}

}