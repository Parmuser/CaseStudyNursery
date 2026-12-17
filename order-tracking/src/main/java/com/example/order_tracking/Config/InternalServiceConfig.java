package com.example.order_tracking.Config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class InternalServiceConfig {

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    public void validate(String providedSecret) {

        if (providedSecret == null || internalServiceSecret == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Internal service access denied"
            );
        }

        boolean valid = MessageDigest.isEqual(
                internalServiceSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        );

        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Internal service access denied"
            );
        }
    }
}

