
package com.example.PaymentService;

import com.example.PaymentService.CustomException.PaymentServiceException;
import com.example.PaymentService.Dto.PaymentRequest;
import com.example.PaymentService.Dto.PaymentStatusResponse;
import com.example.PaymentService.Dto.PaymentVerificationRequest;
import com.example.PaymentService.Entity.Payment;
import com.example.PaymentService.Entity.PaymentStatus;
import com.example.PaymentService.Repository.PaymentRepository;
import com.example.PaymentService.ServiceImpl.OrderClientService;
import com.example.PaymentService.ServiceImpl.PaymentPersistenceService;
import com.example.PaymentService.ServiceImpl.PaymentServiceImpl;
import com.razorpay.Order;
import com.razorpay.OrderClient;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private RazorpayClient razorpayClient;

    @Mock
    private OrderClient razorpayOrderClient;

    @Mock
    private PaymentRepository repository;

    @Mock
    private OrderClientService orderClientService;

    @Mock
    private PaymentPersistenceService paymentPersistenceService;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private final String secret = "test-razorpay-secret";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                razorpayClient,
                "orders",
                razorpayOrderClient
        );

        ReflectionTestUtils.setField(
                paymentService,
                "razorpayKeySecret",
                secret
        );
    }

    private Payment createPayment(
            Long id,
            Long orderId,
            String razorpayOrderId,
            PaymentStatus status) {

        return Payment.builder()
                .id(id)
                .orderId(orderId)
                .amount(500.0)
                .razorpayOrderId(razorpayOrderId)
                .paymentStatus(status)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private PaymentVerificationRequest verificationRequest() {
        PaymentVerificationRequest request =
                new PaymentVerificationRequest();

        request.setRazorpayOrderId("order_123");
        request.setRazorpayPaymentId("pay_123");
        request.setRazorpaySignature("signature_123");

        return request;
    }

    @Test
    void createPayment_success() throws Exception {

        PaymentRequest request = new PaymentRequest();
        request.setOrderId(100L);
        request.setAmount(500.0);

        Order razorpayOrder = mock(Order.class);

        when(razorpayOrder.get("id"))
                .thenReturn("order_123");

        when(razorpayOrderClient.create(any(JSONObject.class)))
                .thenReturn(razorpayOrder);

        when(repository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = paymentService.createPayment(request);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertEquals("order_123", response.getRazorpayOrderId());
        assertEquals(500.0, response.getAmount());
        assertEquals("INR", response.getCurrency());

        verify(razorpayOrderClient).create(any(JSONObject.class));
        verify(repository).save(any(Payment.class));
    }

    @Test
    void createPayment_razorpayFailure() throws Exception {

        PaymentRequest request = new PaymentRequest();
        request.setOrderId(100L);
        request.setAmount(500.0);

        doThrow(new RuntimeException("Razorpay unavailable"))
                .when(razorpayOrderClient)
                .create(any(JSONObject.class));

        assertThrows(
                RuntimeException.class,
                () -> paymentService.createPayment(request)
        );

        verify(repository, never()).save(any(Payment.class));
    }

    @Test
    void verifyPayment_paymentNotFound() {

        PaymentVerificationRequest request = verificationRequest();

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.empty());

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.verifyPayment(request, "Bearer token")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void verifyPayment_paymentExpired() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.EXPIRED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.verifyPayment(
                        verificationRequest(), "Bearer token"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void verifyPayment_paymentFailed() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.FAILED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.verifyPayment(
                        verificationRequest(), "Bearer token"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void verifyPayment_paymentRefunded() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.REFUNDED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.verifyPayment(
                        verificationRequest(), "Bearer token"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void verifyPayment_invalidSignature() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.CREATED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        try (MockedStatic<Utils> utils = mockStatic(Utils.class)) {

            utils.when(() -> Utils.verifyPaymentSignature(
                    any(JSONObject.class),
                    eq(secret)
            )).thenReturn(false);

            PaymentServiceException exception = assertThrows(
                    PaymentServiceException.class,
                    () -> paymentService.verifyPayment(
                            verificationRequest(), "Bearer token"
                    )
            );

            assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        }

        verify(paymentPersistenceService, never())
                .markPaymentSuccessful(anyLong(), anyString());
    }

    @Test
    void verifyPayment_success() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.CREATED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        try (MockedStatic<Utils> utils = mockStatic(Utils.class)) {

            utils.when(() -> Utils.verifyPaymentSignature(
                    any(JSONObject.class),
                    eq(secret)
            )).thenReturn(true);

            String response = paymentService.verifyPayment(
                    verificationRequest(), "Bearer token"
            );

            assertEquals("Payment Verified Successfully", response);
        }

        verify(paymentPersistenceService)
                .markPaymentSuccessful(1L, "pay_123");

        verify(orderClientService)
                .confirmOrder(100L, "Bearer token");
    }

    @Test
    void verifyPayment_alreadySuccessful() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.SUCCESS
        );

        payment.setRazorpayPaymentId("pay_123");

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        try (MockedStatic<Utils> utils = mockStatic(Utils.class)) {

            utils.when(() -> Utils.verifyPaymentSignature(
                    any(JSONObject.class),
                    eq(secret)
            )).thenReturn(true);

            String response = paymentService.verifyPayment(
                    verificationRequest(), "Bearer token"
            );

            assertEquals(
                    "Payment Already Verified Successfully",
                    response
            );
        }

        verify(orderClientService)
                .confirmOrder(100L, "Bearer token");

        verify(paymentPersistenceService, never())
                .markPaymentSuccessful(anyLong(), anyString());
    }

    @Test
    void verifyPayment_alreadySuccessfulWithDifferentPaymentId() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.SUCCESS
        );

        payment.setRazorpayPaymentId("different_payment_id");

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        try (MockedStatic<Utils> utils = mockStatic(Utils.class)) {

            utils.when(() -> Utils.verifyPaymentSignature(
                    any(JSONObject.class),
                    eq(secret)
            )).thenReturn(true);

            PaymentServiceException exception = assertThrows(
                    PaymentServiceException.class,
                    () -> paymentService.verifyPayment(
                            verificationRequest(), "Bearer token"
                    )
            );

            assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        }
    }

    @Test
    void verifyPayment_orderServiceFailure() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.CREATED
        );

        when(repository.findByRazorpayOrderId("order_123"))
                .thenReturn(Optional.of(payment));

        doThrow(new RuntimeException("Order service unavailable"))
                .when(orderClientService)
                .confirmOrder(100L, "Bearer token");

        try (MockedStatic<Utils> utils = mockStatic(Utils.class)) {

            utils.when(() -> Utils.verifyPaymentSignature(
                    any(JSONObject.class),
                    eq(secret)
            )).thenReturn(true);

            PaymentServiceException exception = assertThrows(
                    PaymentServiceException.class,
                    () -> paymentService.verifyPayment(
                            verificationRequest(), "Bearer token"
                    )
            );

            assertEquals(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    exception.getStatus()
            );
        }
    }

    @Test
    void handlePaymentFailure_paymentNotFound() {

        when(repository.findById(1L))
                .thenReturn(Optional.empty());

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.handlePaymentFailure(
                        1L, "Bearer token"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void handlePaymentFailure_paymentAlreadySuccessful() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.SUCCESS
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(payment));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.handlePaymentFailure(
                        1L, "Bearer token"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void handlePaymentFailure_alreadyFailed() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.FAILED
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(payment));

        String response = paymentService.handlePaymentFailure(
                1L, "Bearer token"
        );

        assertEquals("Payment is already marked as failed", response);

        verify(orderClientService, never())
                .cancelOrder(anyLong(), anyString());
    }

    @Test
    void handlePaymentFailure_success() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.CREATED
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(payment));

        when(repository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        String response = paymentService.handlePaymentFailure(
                1L, "Bearer token"
        );

        assertEquals(
                "Payment marked as failed and order cancelled",
                response
        );

        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());

        verify(orderClientService)
                .cancelOrder(100L, "Bearer token");

        verify(repository).save(payment);
    }

    @Test
    void handlePaymentFailure_orderServiceFailure() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.CREATED
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(payment));

        doThrow(new RuntimeException("Order service unavailable"))
                .when(orderClientService)
                .cancelOrder(100L, "Bearer token");

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentService.handlePaymentFailure(
                        1L, "Bearer token"
                )
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                exception.getStatus()
        );
    }
    
    @Test
    void getPaymentStatus_paymentFound() {

        Payment payment = createPayment(
                1L, 100L, "order_123", PaymentStatus.SUCCESS
        );

        when(repository.findFirstByOrderIdOrderByCreatedAtDesc(100L))
                .thenReturn(Optional.of(payment));

        PaymentStatusResponse response =
                paymentService.getPaymentStatus(100L);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertEquals(
                PaymentStatus.SUCCESS,
                response.getPaymentStatus()
        );
    }

    @Test
    void getPaymentStatus_paymentNotFound() {

        when(repository.findFirstByOrderIdOrderByCreatedAtDesc(100L))
                .thenReturn(Optional.empty());

        PaymentStatusResponse response =
                paymentService.getPaymentStatus(100L);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertNull(response.getPaymentStatus());
    }

@Test
void expirePayment_paymentNotFound() {

    when(repository.findPaymentsByOrderIdForUpdate(100L))
            .thenReturn(Collections.emptyList());

    PaymentStatusResponse response = paymentService.expirePayment(100L);

    assertNotNull(response);
    assertEquals(100L, response.getOrderId());
    assertNull(response.getPaymentStatus());

    verify(repository, never()).save(any(Payment.class));
}

@Test
void expirePayment_createdPayment() {

    Payment payment = createPayment(
            1L, 100L, "order_123", PaymentStatus.CREATED
    );

    when(repository.findPaymentsByOrderIdForUpdate(100L))
            .thenReturn(List.of(payment));

    when(repository.save(any(Payment.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

    PaymentStatusResponse response = paymentService.expirePayment(100L);

    assertEquals(PaymentStatus.EXPIRED, response.getPaymentStatus());
    assertEquals(PaymentStatus.EXPIRED, payment.getPaymentStatus());

    verify(repository).save(payment);
}

@Test
void expirePayment_successfulPayment() {

    Payment payment = createPayment(
            1L, 100L, "order_123", PaymentStatus.SUCCESS
    );

    when(repository.findPaymentsByOrderIdForUpdate(100L))
            .thenReturn(List.of(payment));

    PaymentStatusResponse response = paymentService.expirePayment(100L);

    assertEquals(PaymentStatus.SUCCESS, response.getPaymentStatus());

    verify(repository, never()).save(any(Payment.class));
}

@Test
void expirePayment_failedPayment() {

    Payment payment = createPayment(
            1L, 100L, "order_123", PaymentStatus.FAILED
    );

    when(repository.findPaymentsByOrderIdForUpdate(100L))
            .thenReturn(List.of(payment));

    PaymentStatusResponse response = paymentService.expirePayment(100L);

    assertEquals(PaymentStatus.FAILED, response.getPaymentStatus());

    verify(repository, never()).save(any(Payment.class));
}

}
