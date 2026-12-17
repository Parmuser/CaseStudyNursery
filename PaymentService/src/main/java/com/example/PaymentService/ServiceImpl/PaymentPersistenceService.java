package com.example.PaymentService.ServiceImpl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.PaymentService.CustomException.PaymentServiceException;
import com.example.PaymentService.Entity.Payment;
import com.example.PaymentService.Entity.PaymentStatus;
import com.example.PaymentService.Repository.PaymentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentPersistenceService {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentPersistenceService.class);

    private final PaymentRepository repository;

    @Transactional
    public void markPaymentSuccessful(
            Long paymentId,
            String razorpayPaymentId) {

        logger.info("Marking payment as SUCCESS. Payment ID: {}", paymentId);

        try {
            Payment payment = repository.findById(paymentId)
                    .orElseThrow(() -> {
                        logger.warn("Payment record not found. Payment ID: {}", paymentId);
                        return new PaymentServiceException(
                                "Payment record not found",
                                HttpStatus.NOT_FOUND
                        );
                    });

            payment.setRazorpayPaymentId(razorpayPaymentId);
            payment.setPaymentStatus(PaymentStatus.SUCCESS);

            repository.saveAndFlush(payment);

            logger.info("Payment successfully marked as SUCCESS. Payment ID: {}", paymentId);

        } catch (PaymentServiceException ex) {
            throw ex;

        } catch (Exception ex) {
            logger.error(
                    "Failed to mark payment as SUCCESS. Payment ID: {}",
                    paymentId,
                    ex
            );

            throw new PaymentServiceException(
                    "Failed to update payment status",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex
            );
        }
    }
}