package com.example.PaymentService;

import com.example.PaymentService.CustomException.PaymentServiceException;
import com.example.PaymentService.Entity.Payment;
import com.example.PaymentService.Entity.PaymentStatus;
import com.example.PaymentService.Repository.PaymentRepository;
import com.example.PaymentService.ServiceImpl.PaymentPersistenceService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentPersistenceServiceTest {

    @Mock
    private PaymentRepository repository;

    @InjectMocks
    private PaymentPersistenceService paymentPersistenceService;


    @Test
    void markPaymentSuccessful_success() {

        Long paymentId = 1L;
        String razorpayPaymentId = "pay_123";

        Payment payment = Payment.builder()
                .id(paymentId)
                .orderId(100L)
                .amount(500.0)
                .razorpayOrderId("order_123")
                .paymentStatus(PaymentStatus.CREATED)
                .build();

        when(repository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        when(repository.saveAndFlush(payment))
                .thenReturn(payment);

        paymentPersistenceService.markPaymentSuccessful(
                paymentId,
                razorpayPaymentId
        );

        assertEquals(
                razorpayPaymentId,
                payment.getRazorpayPaymentId()
        );

        assertEquals(
                PaymentStatus.SUCCESS,
                payment.getPaymentStatus()
        );

        verify(repository).findById(paymentId);
        verify(repository).saveAndFlush(payment);
    }

    @Test
    void markPaymentSuccessful_paymentNotFound() {

        Long paymentId = 1L;

        when(repository.findById(paymentId))
                .thenReturn(Optional.empty());

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentPersistenceService.markPaymentSuccessful(
                        paymentId,
                        "pay_123"
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatus()
        );

        verify(repository, never()).saveAndFlush(any(Payment.class));
    }

    @Test
    void markPaymentSuccessful_databaseFailure() {

        Long paymentId = 1L;

        Payment payment = Payment.builder()
                .id(paymentId)
                .orderId(100L)
                .amount(500.0)
                .razorpayOrderId("order_123")
                .paymentStatus(PaymentStatus.CREATED)
                .build();

        when(repository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        when(repository.saveAndFlush(payment))
                .thenThrow(new RuntimeException("Database unavailable"));

        PaymentServiceException exception = assertThrows(
                PaymentServiceException.class,
                () -> paymentPersistenceService.markPaymentSuccessful(
                        paymentId,
                        "pay_123"
                )
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                exception.getStatus()
        );

        assertNotNull(exception.getCause());

        verify(repository).saveAndFlush(payment);
    }
}
