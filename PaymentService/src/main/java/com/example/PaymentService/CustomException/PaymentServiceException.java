package com.example.PaymentService.CustomException;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class PaymentServiceException extends RuntimeException {

    private final HttpStatus status;

    public PaymentServiceException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public PaymentServiceException(
            String message,
            HttpStatus status,
            Throwable cause) {

        super(message, cause);
        this.status = status;
    }
}

