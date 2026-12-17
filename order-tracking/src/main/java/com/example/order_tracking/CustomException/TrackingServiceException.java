package com.example.order_tracking.CustomException;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class TrackingServiceException extends RuntimeException {

    private final HttpStatus status;

    public TrackingServiceException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public TrackingServiceException(
            String message,
            HttpStatus status,
            Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}
