package com.example.OrderService.ServiceImpl;

import com.example.OrderService.Client.AuthClient;
import com.example.OrderService.Client.PaymentClient;
import com.example.OrderService.Client.PlantClient;
import com.example.OrderService.Client.TrackingClient;

import com.example.OrderService.CustomException.OrderServiceException;

import com.example.OrderService.Dto.CreateTrackingRequest;
import com.example.OrderService.Dto.PaymentStatusResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.ReservationRequest;
import com.example.OrderService.Dto.TrackingResponse;
import com.example.OrderService.Dto.UpdateTrackingRequest;
import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.Dto.UserResponse;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderClientService {

    private final AuthClient authClient;
    private final PaymentClient paymentClient;
    private final PlantClient plantClient;
    private final TrackingClient trackingClient;

    @CircuitBreaker(
            name = "authService",
            fallbackMethod = "getMyProfileFallback"
    )
    public UserProfileResponse getMyProfile(String token) {

        log.info("Calling Auth Service to fetch user profile");

        return authClient.getMyProfile(token);
    }

    public UserProfileResponse getMyProfileFallback(
            String token,
            Throwable exception) {

        log.error(
                "Auth Service unavailable while fetching user profile: {}",
                exception.getMessage()
        );

        throw new OrderServiceException(
                "User profile service is temporarily unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "paymentService",
            fallbackMethod = "getPaymentStatusFallback"
    )
    public PaymentStatusResponse getPaymentStatus(
            Long orderId,
            String secret) {

        log.info("Fetching payment status for orderId: {}", orderId);

        return paymentClient.getPaymentStatus(orderId, secret);
    }

    public PaymentStatusResponse getPaymentStatusFallback(
            Long orderId,
            String secret,
            Throwable exception) {

        log.error(
                "Payment Service unavailable for orderId: {}. Reason: {}",
                orderId,
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Payment status service is temporarily unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "plantService",
            fallbackMethod = "getProductByIdFallback"
    )
    public PlantResponse getProductById(
            String token,
            Long id) {

        log.info("Fetching plant details for plantId: {}", id);

        return plantClient.getProductById(token, id);
    }

    public PlantResponse getProductByIdFallback(
            String token,
            Long id,
            Throwable exception) {

        log.error(
                "Plant Service unavailable while fetching plantId: {}. Reason: {}",
                id,
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Plant service is temporarily unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "plantService",
            fallbackMethod = "reserveStockFallback"
    )
    public void reserveStock(
            String secret,
            ReservationRequest request) {

        log.info("Calling Plant Service to reserve stock");

        plantClient.reserveStock(secret, request);
    }

    public void reserveStockFallback(
            String secret,
            ReservationRequest request,
            Throwable exception) {

        log.error(
                "Stock reservation failed because Plant Service is unavailable: {}",
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Unable to reserve stock because Plant Service is unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "plantService",
            fallbackMethod = "confirmReservationFallback"
    )
    public void confirmReservation(
            String secret,
            ReservationRequest request) {

        log.info("Calling Plant Service to confirm reservation");

        plantClient.confirmReservation(secret, request);
    }

    public void confirmReservationFallback(
            String secret,
            ReservationRequest request,
            Throwable exception) {

        log.error(
                "Stock reservation confirmation failed: {}",
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Unable to confirm stock reservation",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "plantService",
            fallbackMethod = "releaseReservationFallback"
    )
    public void releaseReservation(
            String secret,
            ReservationRequest request) {

        log.info("Calling Plant Service to release reservation");

        plantClient.releaseReservation(secret, request);
    }

    public void releaseReservationFallback(
            String secret,
            ReservationRequest request,
            Throwable exception) {

        log.error(
                "Stock release failed because Plant Service is unavailable: {}",
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Unable to release stock reservation",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "trackingService",
            fallbackMethod = "createTrackingFallback"
    )
    public void createTracking(
            String secret,
            CreateTrackingRequest request) {

        log.info("Calling Tracking Service to create tracking");

        trackingClient.createTracking(secret, request);
    }

    public void createTrackingFallback(
            String secret,
            CreateTrackingRequest request,
            Throwable exception) {

        log.error(
                "Tracking creation failed because Tracking Service is unavailable: {}",
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Tracking service is temporarily unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "trackingService",
            fallbackMethod = "updateTrackingFallback"
    )
    public void updateTracking(
            String secret,
            Long orderId,
            UpdateTrackingRequest request) {

        log.info("Updating tracking for orderId: {}", orderId);

        trackingClient.updateTracking(secret, orderId, request);
    }

    public void updateTrackingFallback(
            String secret,
            Long orderId,
            UpdateTrackingRequest request,
            Throwable exception) {

        log.error(
                "Tracking update failed for orderId: {}. Reason: {}",
                orderId,
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Unable to update tracking for orderId: " + orderId,
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
        name = "authService",
        fallbackMethod = "getDeliveryAgentByIdFallback"
    )
    public UserResponse getDeliveryAgentById(
            String token,
            Long id) {

        log.info(
            "Validating delivery agent through Auth Service. User ID: {}",
            id
        );

        return authClient.getDeliveryAgentById(token, id);
    }

    public UserResponse getDeliveryAgentByIdFallback(
            String token,
            Long id,
            Throwable exception) {

        log.error(
            "Auth Service unavailable while validating delivery agent ID: {}. Reason: {}",
            id,
            exception.getMessage()
        );

        throw new OrderServiceException(
            "Unable to validate delivery agent because Auth Service is temporarily unavailable",
            HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "paymentService",
            fallbackMethod = "expirePaymentFallback"
    )
    public PaymentStatusResponse expirePayment(
            Long orderId,
            String secret) {

        log.info(
                "Requesting Payment Service to expire payment. OrderId: {}",
                orderId
        );

        return paymentClient.expirePayment(orderId, secret);
    }

    public PaymentStatusResponse expirePaymentFallback(
            Long orderId,
            String secret,
            Throwable exception) {

        log.error(
                "Payment expiry failed because Payment Service is unavailable. " +
                "OrderId: {}. Reason: {}",
                orderId,
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Payment expiry service is temporarily unavailable",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @CircuitBreaker(
            name = "trackingService",
            fallbackMethod = "getTrackingByOrderIdFallback"
    )
    public TrackingResponse getTrackingByOrderId(
            String token,
            Long orderId) {

        log.info(
                "Fetching tracking details for orderId: {}",
                orderId
        );

        return trackingClient.getTrackingByOrderId(token, orderId);
    }

    public TrackingResponse getTrackingByOrderIdFallback(
            String token,
            Long orderId,
            Throwable exception) {

        log.error(
                "Failed to retrieve tracking details. OrderId={}, Reason={}",
                orderId,
                exception.getMessage()
        );

        throw new OrderServiceException(
                "Unable to retrieve tracking details from Tracking Service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }
    	
    	@CircuitBreaker(
    		    name = "plantService",
    		    fallbackMethod = "restoreConfirmedReservationFallback"
    		)
    		public void restoreConfirmedReservation(
    		        String secret,
    		        ReservationRequest request) {

    		    plantClient.restoreConfirmedReservation(secret, request);
    		}

    		public void restoreConfirmedReservationFallback(
    		        String secret,
    		        ReservationRequest request,
    		        Throwable exception) {

    		    log.error(
    		        "Confirmed stock restoration failed. OrderId={}, PlantId={}, Reason={}",
    		        request.getOrderId(),
    		        request.getPlantId(),
    		        exception.getMessage()
    		    );

    		    throw new IllegalStateException(
    		        "Plant Service is temporarily unavailable. "
    		        + "Confirmed stock restoration must be retried.",
    		        exception
    		    );
    		}

}