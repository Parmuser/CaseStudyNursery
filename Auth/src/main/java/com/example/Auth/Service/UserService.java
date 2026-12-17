package com.example.Auth.Service;

import java.util.List;

import com.example.Auth.Dto.CreateDeliveryAgentRequest;
import com.example.Auth.Dto.LoginRequest;
import com.example.Auth.Dto.RegisterRequest;
import com.example.Auth.Dto.UpdateProfileRequest;
import com.example.Auth.Dto.UserProfileResponse;
import com.example.Auth.Dto.UserResponse;
import com.example.Auth.Entity.Role;
import com.example.Auth.Entity.User;

public interface UserService {

	User userRegister(RegisterRequest request);
	String UserLogin(LoginRequest loginrequest);
	List<UserResponse> getAllUsersByRole(Role role);
	UserProfileResponse getMyProfile(String email);

	UserProfileResponse updateMyProfile(
	    String email,
	    UpdateProfileRequest request
	);
	UserResponse createDeliveryAgent(CreateDeliveryAgentRequest request);
	 UserResponse getDeliveryAgentById(Long id);
}
