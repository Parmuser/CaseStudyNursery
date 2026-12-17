package com.example.Auth.Dto;

import com.example.Auth.Entity.Role;

import lombok.Data;

@Data
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private Role role;
}