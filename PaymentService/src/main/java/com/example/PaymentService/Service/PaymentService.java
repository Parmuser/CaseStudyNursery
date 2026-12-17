package com.example.PaymentService.Service;

import com.example.PaymentService.Dto.PaymentRequest;
import com.example.PaymentService.Dto.PaymentResponse;
import com.example.PaymentService.Dto.PaymentStatusResponse;
import com.example.PaymentService.Dto.PaymentVerificationRequest;
import com.example.PaymentService.Entity.PaymentStatus;

public interface PaymentService {

    PaymentResponse createPayment(
            PaymentRequest request)
            throws Exception;

    String verifyPayment(
            PaymentVerificationRequest request, String token);
    String handlePaymentFailure(Long paymentId, String token);
    
    PaymentStatusResponse getPaymentStatus(Long orderId);
    
    PaymentStatusResponse expirePayment(Long orderId);
}
