package com.example.Auth.CustomException;


import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class AuthServiceException extends RuntimeException {

    private final HttpStatus status;

    public AuthServiceException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public AuthServiceException(
            String message,
            HttpStatus status,
            Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}