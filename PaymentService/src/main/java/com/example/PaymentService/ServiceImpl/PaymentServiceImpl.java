
package com.example.PaymentService.ServiceImpl;

import java.time.LocalDateTime;
import java.util.List;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.PaymentService.Dto.PaymentRequest;
import com.example.PaymentService.Dto.PaymentResponse;
import com.example.PaymentService.Dto.PaymentStatusResponse;
import com.example.PaymentService.Dto.PaymentVerificationRequest;
import com.example.PaymentService.Entity.Payment;
import com.example.PaymentService.Entity.PaymentStatus;
import com.example.PaymentService.Repository.PaymentRepository;
import com.example.PaymentService.Service.PaymentService;
import com.example.PaymentService.CustomException.PaymentServiceException;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final RazorpayClient razorpayClient;

    private final PaymentRepository repository;

    private final OrderClientService orderClientService;

    private final PaymentPersistenceService paymentPersistenceService;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    @Override
    public PaymentResponse createPayment(PaymentRequest request)
            throws Exception {

        log.info("Starting payment creation. OrderId={}, Amount={}",
                request.getOrderId(), request.getAmount());

        try {

            JSONObject options = new JSONObject();

            options.put("amount", request.getAmount() * 100);
            options.put("currency", "INR");
            options.put("receipt", "receipt_" + request.getOrderId());

            log.info("Creating Razorpay order. OrderId={}",
                    request.getOrderId());

            Order razorpayOrder = razorpayClient.orders.create(options);

            log.info("Razorpay order created successfully. OrderId={}, RazorpayOrderId={}",
                    request.getOrderId(), razorpayOrder.get("id"));

            Payment payment = Payment.builder()
                    .orderId(request.getOrderId())
                    .amount(request.getAmount())
                    .razorpayOrderId(razorpayOrder.get("id"))
                    .paymentStatus(PaymentStatus.CREATED)
                    .createdAt(LocalDateTime.now())
                    .build();

            repository.save(payment);

            log.info("Payment record saved. PaymentId={}, OrderId={}, Status={}",
                    payment.getId(),
                    payment.getOrderId(),
                    payment.getPaymentStatus());

            return PaymentResponse.builder()
                    .paymentId(payment.getId())
                    .razorpayOrderId(payment.getRazorpayOrderId())
                    .orderId(payment.getOrderId())
                    .amount(payment.getAmount())
                    .currency("INR")
                    .build();

        } catch (Exception ex) {

            log.error("Payment creation failed. OrderId={}",
                    request.getOrderId(), ex);

            throw ex;
        }
    }

    @Override
    public String verifyPayment(
            PaymentVerificationRequest request,
            String token) {

        log.info("Starting payment verification. RazorpayOrderId={}",
                request.getRazorpayOrderId());

        Payment payment = repository
                .findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> {

                    log.warn("Payment record not found. RazorpayOrderId={}",
                            request.getRazorpayOrderId());

                    return new PaymentServiceException(
                            "Payment record not found",
                            HttpStatus.NOT_FOUND);
                });

        log.info("Payment record found. PaymentId={}, OrderId={}, Status={}",
                payment.getId(),
                payment.getOrderId(),
                payment.getPaymentStatus());

        if (payment.getPaymentStatus() == PaymentStatus.EXPIRED) {

            log.warn("Payment verification rejected because payment expired. PaymentId={}",
                    payment.getId());

            throw new PaymentServiceException(
                    "Payment has expired",
                    HttpStatus.CONFLICT);
        }

        if (payment.getPaymentStatus() == PaymentStatus.FAILED ||
                payment.getPaymentStatus() == PaymentStatus.REFUNDED) {

            log.warn("Payment verification rejected. PaymentId={}, Status={}",
                    payment.getId(), payment.getPaymentStatus());

            throw new PaymentServiceException(
                    "Payment is not eligible for verification",
                    HttpStatus.CONFLICT);
        }

        try {

            JSONObject options = new JSONObject();

            options.put(
                    "razorpay_order_id",
                    request.getRazorpayOrderId());

            options.put(
                    "razorpay_payment_id",
                    request.getRazorpayPaymentId());

            options.put(
                    "razorpay_signature",
                    request.getRazorpaySignature());

            log.info("Verifying Razorpay payment signature. PaymentId={}",
                    payment.getId());

            boolean verified =
                    com.razorpay.Utils.verifyPaymentSignature(
                            options,
                            razorpayKeySecret);

            if (!verified) {

                log.warn("Invalid payment signature. PaymentId={}",
                        payment.getId());

                throw new PaymentServiceException(
                        "Invalid payment signature",
                        HttpStatus.BAD_REQUEST);
            }

            log.info("Payment signature verified successfully. PaymentId={}",
                    payment.getId());

            if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {

                log.info("Duplicate payment verification request. PaymentId={}",
                        payment.getId());

                if (!request.getRazorpayPaymentId()
                        .equals(payment.getRazorpayPaymentId())) {

                    log.warn("Payment ID mismatch during duplicate verification. PaymentId={}",
                            payment.getId());

                    throw new PaymentServiceException(
                            "Payment ID does not match existing successful payment",
                            HttpStatus.CONFLICT);
                }

                log.info("Retrying order confirmation for successful payment. OrderId={}",
                        payment.getOrderId());

                orderClientService.confirmOrder(
                        payment.getOrderId(),
                        token);

                log.info("Order confirmation retry completed. OrderId={}",
                        payment.getOrderId());

                return "Payment Already Verified Successfully";
            }

            log.info("Marking payment as SUCCESS. PaymentId={}",
                    payment.getId());

            paymentPersistenceService.markPaymentSuccessful(
                    payment.getId(),
                    request.getRazorpayPaymentId());

            log.info("Payment SUCCESS committed. PaymentId={}, OrderId={}",
                    payment.getId(), payment.getOrderId());

            log.info("Calling Order Service for order confirmation. OrderId={}",
                    payment.getOrderId());

            orderClientService.confirmOrder(
                    payment.getOrderId(),
                    token);

            log.info("Order confirmed successfully after payment. OrderId={}",
                    payment.getOrderId());

            return "Payment Verified Successfully";

        } catch (PaymentServiceException ex) {

            throw ex;

        } catch (Exception ex) {

            log.error("Payment verification or order confirmation failed. PaymentId={}, OrderId={}",
                    payment.getId(), payment.getOrderId(), ex);

            throw new PaymentServiceException(
                    "Payment verification or order confirmation failed",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex);
        }
    }

    public String handlePaymentFailure(
            Long paymentId,
            String token) {

        log.info("Handling payment failure. PaymentId={}", paymentId);

        Payment payment = repository.findById(paymentId)
                .orElseThrow(() -> {

                    log.warn("Payment record not found. PaymentId={}",
                            paymentId);

                    return new PaymentServiceException(
                            "Payment record not found",
                            HttpStatus.NOT_FOUND);
                });

        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {

            log.warn("Cannot mark successful payment as failed. PaymentId={}",
                    paymentId);

            throw new PaymentServiceException(
                    "Successful payment cannot be marked as failed",
                    HttpStatus.CONFLICT);
        }

        if (payment.getPaymentStatus() == PaymentStatus.FAILED) {

            log.info("Payment is already marked as failed. PaymentId={}",
                    paymentId);

            return "Payment is already marked as failed";
        }

        log.info("Requesting Order Service to cancel order. OrderId={}",
                payment.getOrderId());

        try {

            orderClientService.cancelOrder(
                    payment.getOrderId(),
                    token);

            log.info("Order cancellation completed. OrderId={}",
                    payment.getOrderId());

            payment.setPaymentStatus(PaymentStatus.FAILED);

            repository.save(payment);

            log.info("Payment marked as FAILED. PaymentId={}", paymentId);

            return "Payment marked as failed and order cancelled";

        } catch (Exception ex) {

            log.error("Payment failure handling failed. PaymentId={}, OrderId={}",
                    paymentId, payment.getOrderId(), ex);

            throw new PaymentServiceException(
                    "Failed to process payment failure and cancel order",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentStatusResponse getPaymentStatus(Long orderId) {

        log.info("Fetching payment status. OrderId={}", orderId);

        Payment payment = repository
                .findFirstByOrderIdOrderByCreatedAtDesc(orderId)
                .orElse(null);

        if (payment == null) {

            log.warn("No payment record found for order. OrderId={}", orderId);

        } else {

            log.info("Payment status retrieved. OrderId={}, Status={}",
                    orderId, payment.getPaymentStatus());
        }

        return PaymentStatusResponse.builder()
                .orderId(orderId)
                .paymentStatus(
                        payment == null ? null : payment.getPaymentStatus()
                )
                .build();
    }


@Transactional
public PaymentStatusResponse expirePayment(Long orderId) {

	List<Payment> payments =
	        repository.findPaymentsByOrderIdForUpdate(orderId);

	if (payments.isEmpty()) {
	    return PaymentStatusResponse.builder()
	            .orderId(orderId)
	            .paymentStatus(null)
	            .build();
	}

	Payment payment = payments.get(0);

    if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
        return PaymentStatusResponse.builder()
                .orderId(orderId)
                .paymentStatus(PaymentStatus.SUCCESS)
                .build();
    }

    if (payment.getPaymentStatus() == PaymentStatus.CREATED) {
        payment.setPaymentStatus(PaymentStatus.EXPIRED);
        repository.save(payment);
    }

    return PaymentStatusResponse.builder()
            .orderId(orderId)
            .paymentStatus(payment.getPaymentStatus())
            .build();
}

}
