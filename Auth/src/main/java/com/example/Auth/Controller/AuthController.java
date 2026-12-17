package com.example.Auth.Controller;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Auth.CustomException.AuthServiceException;
import com.example.Auth.Dto.CreateDeliveryAgentRequest;
import com.example.Auth.Dto.LoginRequest;
import com.example.Auth.Dto.RegisterRequest;
import com.example.Auth.Dto.UpdateProfileRequest;
import com.example.Auth.Dto.UserProfileResponse;
import com.example.Auth.Dto.UserResponse;
import com.example.Auth.Entity.Role;
import com.example.Auth.Entity.User;
import com.example.Auth.Service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final Logger log =
            LoggerFactory.getLogger(AuthController.class);

    private final UserService userservice;

    @PostMapping("/register")
    public ResponseEntity<User> register(
            @Valid @RequestBody RegisterRequest request) {

        log.info("Received user registration request");

        try {
            User user = userservice.userRegister(request);

            log.info(
                    "User registration completed successfully. User ID: {}",
                    user.getId()
            );

            return new ResponseEntity<>(user, HttpStatus.CREATED);

        } catch (AuthServiceException ex) {

            log.warn(
                    "User registration failed. Reason: {}",
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error during user registration", ex);
            throw ex;
        }
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(
            @Valid @RequestBody LoginRequest loginrequest) {

        log.info("Received login request");

        try {
            String token = userservice.UserLogin(loginrequest);

            log.info("User login completed successfully");

            return new ResponseEntity<>(token, HttpStatus.ACCEPTED);

        } catch (AuthServiceException ex) {

            log.warn(
                    "Login failed. Reason: {}",
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error during login", ex);
            throw ex;
        }
    }

    @PreAuthorize("hasRole('Admin')")
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {

        log.info("Received request to retrieve all regular users");

        try {
            List<UserResponse> users =
                    userservice.getAllUsersByRole(Role.User);

            log.info(
                    "Successfully retrieved {} regular users",
                    users.size()
            );

            return ResponseEntity.ok(users);

        } catch (AuthServiceException ex) {

            log.warn(
                    "Failed to retrieve users. Reason: {}",
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error retrieving users", ex);
            throw ex;
        }
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getMyProfile(
            Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("Profile retrieval rejected: user is not authenticated");

            throw new AuthServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String email = authentication.getName();

        log.info("Received profile retrieval request");

        try {
            UserProfileResponse response =
                    userservice.getMyProfile(email);

            log.info("Profile retrieved successfully");

            return ResponseEntity.ok(response);

        } catch (AuthServiceException ex) {

            log.warn(
                    "Profile retrieval failed. Reason: {}",
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error retrieving profile", ex);
            throw ex;
        }
    }

    @PutMapping("/profile")
    public ResponseEntity<UserProfileResponse> updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request) {

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("Profile update rejected: user is not authenticated");

            throw new AuthServiceException(
                    "Authentication is required",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String email = authentication.getName();

        log.info("Received profile update request");

        try {
            UserProfileResponse response =
                    userservice.updateMyProfile(email, request);

            log.info("Profile updated successfully");

            return ResponseEntity.ok(response);

        } catch (AuthServiceException ex) {

            log.warn(
                    "Profile update failed. Reason: {}",
                    ex.getMessage()
            );

            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error updating profile", ex);
            throw ex;
        }
    }
    

@PreAuthorize("hasRole('Admin')")
@PostMapping("/admin/delivery-agents")
public ResponseEntity<UserResponse> createDeliveryAgent(
        @Valid @RequestBody CreateDeliveryAgentRequest request) {

    log.info("Received delivery agent creation request");

    try {
        UserResponse agent = userservice.createDeliveryAgent(request);

        log.info(
            "Delivery agent created successfully. User ID: {}",
            agent.getId()
        );

        return new ResponseEntity<>(agent, HttpStatus.CREATED);

    } catch (RuntimeException ex) {

        log.warn(
            "Delivery agent creation failed. Reason: {}",
            ex.getMessage()
        );

        throw ex;
    }
}

@PreAuthorize("hasRole('Admin')")
@GetMapping("/admin/delivery-agents")
public ResponseEntity<List<UserResponse>> getAllDeliveryAgents() {

    log.info("Received request to retrieve all delivery agents");

    try {
        List<UserResponse> agents =
                userservice.getAllUsersByRole(Role.Delivery_Agent);

        log.info(
                "Successfully retrieved {} delivery agents",
                agents.size()
        );

        return ResponseEntity.ok(agents);

    } catch (AuthServiceException ex) {
        log.warn(
                "Failed to retrieve delivery agents. Reason: {}",
                ex.getMessage()
        );
        throw ex;

    } catch (Exception ex) {
        log.error(
                "Unexpected error retrieving delivery agents",
                ex
        );
        throw ex;
    }
}


@PreAuthorize("hasRole('Admin')")
@GetMapping("/admin/delivery-agents/{id}")
public ResponseEntity<UserResponse> getDeliveryAgentById(
        @org.springframework.web.bind.annotation.PathVariable Long id) {

    log.info(
        "Received request to validate delivery agent. User ID: {}",
        id
    );

    UserResponse agent = userservice.getDeliveryAgentById(id);

    return ResponseEntity.ok(agent);
}


}