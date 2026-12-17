package com.example.Auth.Dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.example.Auth.Entity.Role;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserProfileResponse {

    private Long id;

    private String name;

    private String email;

    private Role role;

    private String phoneNumber;

    private LocalDate dateOfBirth;

    private String addressLine1;

    private String addressLine2;

    private String city;

    private String state;

    private String pinCode;

    private String country;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
