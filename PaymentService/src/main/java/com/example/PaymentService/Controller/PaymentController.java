
package com.example.PaymentService.Controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.PaymentService.CustomException.PaymentServiceException;
import com.example.PaymentService.Dto.PaymentRequest;
import com.example.PaymentService.Dto.PaymentResponse;
import com.example.PaymentService.Dto.PaymentStatusResponse;
import com.example.PaymentService.Dto.PaymentVerificationRequest;
import com.example.PaymentService.Service.PaymentService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService service;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @PostMapping("/create")
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestBody PaymentRequest request) throws Exception {

        logger.info("Received request to create payment");

        try {
            PaymentResponse response = service.createPayment(request);

            logger.info(
                    "Payment creation completed. Order ID: {}",
                    response.getOrderId()
            );

            return ResponseEntity.ok(response);

        } catch (PaymentServiceException ex) {
            logger.warn("Payment creation failed: {}", ex.getMessage());
            throw ex;

        } catch (Exception ex) {
            logger.error("Unexpected error while creating payment", ex);

            throw new PaymentServiceException(
                    "Unable to create payment",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<String> verifyPayment(
            @RequestBody PaymentVerificationRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        logger.info("Received payment verification request");

        if (jwt == null) {
            logger.warn("Payment verification rejected: authenticated JWT is missing");

            throw new PaymentServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String token = "Bearer " + jwt.getTokenValue();

        try {
            String response = service.verifyPayment(request, token);

            logger.info("Payment verification request completed successfully");

            return ResponseEntity.ok(response);

        } catch (PaymentServiceException ex) {
            logger.warn("Payment verification failed: {}", ex.getMessage());
            throw ex;

        } catch (Exception ex) {
            logger.error("Unexpected error during payment verification", ex);

            throw new PaymentServiceException(
                    "Unable to verify payment",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    private void validateInternalService(String providedSecret) {

        if (providedSecret == null ||
                !MessageDigest.isEqual(
                        internalServiceSecret.getBytes(StandardCharsets.UTF_8),
                        providedSecret.getBytes(StandardCharsets.UTF_8))) {

            logger.warn("Internal payment request rejected: invalid service credentials");

            throw new PaymentServiceException(
                    "Invalid internal service credentials",
                    HttpStatus.FORBIDDEN
            );
        }

        logger.debug("Internal service credentials validated");
    }

    @GetMapping("/internal/orders/{orderId}/status")
    public ResponseEntity<PaymentStatusResponse> getPaymentStatus(
            @PathVariable Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret) {

        logger.info(
                "Received internal payment status request. Order ID: {}",
                orderId
        );

        validateInternalService(secret);

        try {
            PaymentStatusResponse response = service.getPaymentStatus(orderId);

            return ResponseEntity.ok(response);

        } catch (PaymentServiceException ex) {
            logger.warn(
                    "Failed to retrieve payment status. Order ID: {}, Reason: {}",
                    orderId,
                    ex.getMessage()
            );
            throw ex;

        } catch (Exception ex) {
            logger.error(
                    "Unexpected error retrieving payment status. Order ID: {}",
                    orderId,
                    ex
            );

            throw new PaymentServiceException(
                    "Unable to retrieve payment status",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }

    @PostMapping("/internal/orders/{orderId}/expire")
    public ResponseEntity<PaymentStatusResponse> expirePayment(
            @PathVariable Long orderId,
            @RequestHeader("X-Internal-Service-Key") String secret) {

        logger.info(
                "Received internal payment expiry request. Order ID: {}",
                orderId
        );

        validateInternalService(secret);

        try {
            PaymentStatusResponse response = service.expirePayment(orderId);

            logger.info(
                    "Payment expiry processed. Order ID: {}, Status: {}",
                    orderId,
                    response.getPaymentStatus()
            );

            return ResponseEntity.ok(response);

        } catch (PaymentServiceException ex) {
            logger.warn(
                    "Payment expiry failed. Order ID: {}, Reason: {}",
                    orderId,
                    ex.getMessage()
            );
            throw ex;

        } catch (Exception ex) {
            logger.error(
                    "Unexpected error during payment expiry. Order ID: {}",
                    orderId,
                    ex
            );

            throw new PaymentServiceException(
                    "Unable to expire payment",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }
}
