package com.example.PaymentService;

import com.example.PaymentService.Controller.PaymentController;
import com.example.PaymentService.CustomException.PaymentServiceException;
import com.example.PaymentService.Dto.PaymentRequest;
import com.example.PaymentService.Dto.PaymentResponse;
import com.example.PaymentService.Dto.PaymentStatusResponse;
import com.example.PaymentService.Dto.PaymentVerificationRequest;
import com.example.PaymentService.Service.PaymentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    @Mock
    private PaymentService service;

    @Mock
    private Jwt jwt;

    @InjectMocks
    private PaymentController paymentController;

    private final String internalSecret = "test-internal-secret";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                paymentController,
                "internalServiceSecret",
                internalSecret
        );
    }


    @Test
    void createPayment_success() throws Exception {

        PaymentRequest request = new PaymentRequest();
        request.setOrderId(100L);
        request.setAmount(500.0);

        PaymentResponse expectedResponse = mock(PaymentResponse.class);

        when(service.createPayment(request))
                .thenReturn(expectedResponse);

        ResponseEntity<PaymentResponse> response =
                paymentController.createPayment(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(expectedResponse, response.getBody());

        verify(service).createPayment(request);
    }

    @Test
    void createPayment_paymentServiceException() throws Exception {

        PaymentRequest request = new PaymentRequest();

        PaymentServiceException expectedException =
                new PaymentServiceException(
                        "Payment creation failed",
                        HttpStatus.BAD_REQUEST
                );

        when(service.createPayment(request))
                .thenThrow(expectedException);

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.createPayment(request)
        );

        assertSame(expectedException, exception);
    }

    @Test
    void createPayment_unexpectedException() throws Exception {

        PaymentRequest request = new PaymentRequest();

        when(service.createPayment(request))
                .thenThrow(new RuntimeException("Unexpected error"));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.createPayment(request)
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                exception.getStatus()
        );

        assertEquals("Unable to create payment", exception.getMessage());
    }


    @Test
    void verifyPayment_success() {

        PaymentVerificationRequest request =
                new PaymentVerificationRequest();

        when(jwt.getTokenValue()).thenReturn("test-jwt-token");

        when(service.verifyPayment(request, "Bearer test-jwt-token"))
                .thenReturn("Payment Verified Successfully");

        ResponseEntity<String> response =
                paymentController.verifyPayment(request, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                "Payment Verified Successfully",
                response.getBody()
        );

        verify(service).verifyPayment(
                request,
                "Bearer test-jwt-token"
        );
    }

    @Test
    void verifyPayment_jwtMissing() {

        PaymentVerificationRequest request =
                new PaymentVerificationRequest();

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.verifyPayment(request, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        assertEquals("Authentication is required", exception.getMessage());

        verifyNoInteractions(service);
    }

    @Test
    void verifyPayment_paymentServiceException() {

        PaymentVerificationRequest request =
                new PaymentVerificationRequest();

        when(jwt.getTokenValue()).thenReturn("test-jwt-token");

        PaymentServiceException expectedException =
                new PaymentServiceException(
                        "Invalid payment signature",
                        HttpStatus.BAD_REQUEST
                );

        when(service.verifyPayment(request, "Bearer test-jwt-token"))
                .thenThrow(expectedException);

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.verifyPayment(request, jwt)
        );

        assertSame(expectedException, exception);
    }

    @Test
    void verifyPayment_unexpectedException() {

        PaymentVerificationRequest request =
                new PaymentVerificationRequest();

        when(jwt.getTokenValue()).thenReturn("test-jwt-token");

        when(service.verifyPayment(request, "Bearer test-jwt-token"))
                .thenThrow(new RuntimeException("Unexpected error"));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.verifyPayment(request, jwt)
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                exception.getStatus()
        );

        assertEquals("Unable to verify payment", exception.getMessage());
    }

    @Test
    void getPaymentStatus_success() {

        Long orderId = 100L;

        PaymentStatusResponse expectedResponse =
                mock(PaymentStatusResponse.class);

        when(service.getPaymentStatus(orderId))
                .thenReturn(expectedResponse);

        ResponseEntity<PaymentStatusResponse> response =
                paymentController.getPaymentStatus(
                        orderId,
                        internalSecret
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(expectedResponse, response.getBody());

        verify(service).getPaymentStatus(orderId);
    }

    @Test
    void getPaymentStatus_invalidSecret() {

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.getPaymentStatus(
                        100L,
                        "wrong-secret"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());

        verifyNoInteractions(service);
    }

    @Test
    void getPaymentStatus_nullSecret() {

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.getPaymentStatus(100L, null)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());

        verifyNoInteractions(service);
    }

    @Test
    void getPaymentStatus_paymentServiceException() {

        Long orderId = 100L;

        PaymentServiceException expectedException =
                new PaymentServiceException(
                        "Payment status unavailable",
                        HttpStatus.NOT_FOUND
                );

        when(service.getPaymentStatus(orderId))
                .thenThrow(expectedException);

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.getPaymentStatus(
                        orderId,
                        internalSecret
                )
        );

        assertSame(expectedException, exception);
    }

    @Test
    void getPaymentStatus_unexpectedException() {

        Long orderId = 100L;

        when(service.getPaymentStatus(orderId))
                .thenThrow(new RuntimeException("Unexpected error"));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentController.getPaymentStatus(
                        orderId,
                        internalSecret
                )
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                exception.getStatus()
        );

        assertEquals(
                "Unable to retrieve payment status",
                exception.getMessage()
        );
    }
}

