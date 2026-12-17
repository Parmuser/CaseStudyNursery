package com.example.Auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import com.example.Auth.Controller.AuthController;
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

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UserService userservice;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private AuthController authController;

    private User user;
    private UserResponse userResponse;
    private UserProfileResponse profileResponse;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setName("Test User");
        user.setEmail("test@gmail.com");
        user.setRole(Role.User);

        userResponse = new UserResponse();
        userResponse.setId(1L);
        userResponse.setName("Test User");
        userResponse.setEmail("test@gmail.com");
        userResponse.setRole(Role.User);

        profileResponse = new UserProfileResponse();
        profileResponse.setId(1L);
        profileResponse.setName("Test User");
        profileResponse.setEmail("test@gmail.com");
        profileResponse.setRole(Role.User);
    }

    @Test
    void register_ShouldReturnCreated() {

        RegisterRequest request = new RegisterRequest();

        when(userservice.userRegister(request)).thenReturn(user);

        ResponseEntity<User> response =
                authController.register(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(user, response.getBody());

        verify(userservice).userRegister(request);
    }

    @Test
    void register_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        RegisterRequest request = new RegisterRequest();

        AuthServiceException exception =
                new AuthServiceException("Registration failed", HttpStatus.BAD_REQUEST);

        when(userservice.userRegister(request)).thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.register(request)
        );

        assertSame(exception, thrown);
    }

    @Test
    void register_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        RegisterRequest request = new RegisterRequest();

        RuntimeException exception =
                new RuntimeException("Unexpected error");

        when(userservice.userRegister(request)).thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.register(request)
        );

        assertSame(exception, thrown);
    }


    @Test
    void login_ShouldReturnAcceptedWithToken() {

        LoginRequest request = new LoginRequest();

        when(userservice.UserLogin(request)).thenReturn("jwt-token");

        ResponseEntity<String> response =
                authController.login(request);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertEquals("jwt-token", response.getBody());

        verify(userservice).UserLogin(request);
    }

    @Test
    void login_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        LoginRequest request = new LoginRequest();

        AuthServiceException exception =
                new AuthServiceException("Invalid credentials", HttpStatus.UNAUTHORIZED);

        when(userservice.UserLogin(request)).thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.login(request)
        );

        assertSame(exception, thrown);
    }

    @Test
    void login_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        LoginRequest request = new LoginRequest();

        RuntimeException exception =
                new RuntimeException("Login error");

        when(userservice.UserLogin(request)).thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.login(request)
        );

        assertSame(exception, thrown);
    }

    @Test
    void getAllUsers_ShouldReturnUsers() {

        when(userservice.getAllUsersByRole(Role.User))
                .thenReturn(List.of(userResponse));

        ResponseEntity<List<UserResponse>> response =
                authController.getAllUsers();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        assertEquals(userResponse, response.getBody().get(0));

        verify(userservice).getAllUsersByRole(Role.User);
    }

    @Test
    void getAllUsers_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        AuthServiceException exception =
                new AuthServiceException("Unable to retrieve users", HttpStatus.INTERNAL_SERVER_ERROR);

        when(userservice.getAllUsersByRole(Role.User))
                .thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.getAllUsers()
        );

        assertSame(exception, thrown);
    }

    @Test
    void getAllUsers_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        RuntimeException exception =
                new RuntimeException("Database error");

        when(userservice.getAllUsersByRole(Role.User))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.getAllUsers()
        );

        assertSame(exception, thrown);
    }

    @Test
    void getMyProfile_ShouldReturnProfile() {

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        when(userservice.getMyProfile("test@gmail.com"))
                .thenReturn(profileResponse);

        ResponseEntity<UserProfileResponse> response =
                authController.getMyProfile(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(profileResponse, response.getBody());

        verify(userservice).getMyProfile("test@gmail.com");
    }

    @Test
    void getMyProfile_WhenAuthenticationIsNull_ShouldThrowUnauthorized() {

        AuthServiceException exception = assertThrows(
                AuthServiceException.class,
                () -> authController.getMyProfile(null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        assertEquals("Authentication is required", exception.getMessage());

        verifyNoInteractions(userservice);
    }

    @Test
    void getMyProfile_WhenUserIsNotAuthenticated_ShouldThrowUnauthorized() {

        when(authentication.isAuthenticated()).thenReturn(false);

        AuthServiceException exception = assertThrows(
                AuthServiceException.class,
                () -> authController.getMyProfile(authentication)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());

        verifyNoInteractions(userservice);
    }

    @Test
    void getMyProfile_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        AuthServiceException exception =
                new AuthServiceException("Profile not found", HttpStatus.NOT_FOUND);

        when(userservice.getMyProfile("test@gmail.com"))
                .thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.getMyProfile(authentication)
        );

        assertSame(exception, thrown);
    }

    @Test
    void getMyProfile_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        RuntimeException exception =
                new RuntimeException("Database error");

        when(userservice.getMyProfile("test@gmail.com"))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.getMyProfile(authentication)
        );

        assertSame(exception, thrown);
    }

    @Test
    void updateMyProfile_ShouldUpdateProfile() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        when(userservice.updateMyProfile("test@gmail.com", request))
                .thenReturn(profileResponse);

        ResponseEntity<UserProfileResponse> response =
                authController.updateMyProfile(authentication, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(profileResponse, response.getBody());

        verify(userservice).updateMyProfile("test@gmail.com", request);
    }

    @Test
    void updateMyProfile_WhenAuthenticationIsNull_ShouldThrowUnauthorized() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        AuthServiceException exception = assertThrows(
                AuthServiceException.class,
                () -> authController.updateMyProfile(null, request)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());

        verifyNoInteractions(userservice);
    }

    @Test
    void updateMyProfile_WhenUserIsNotAuthenticated_ShouldThrowUnauthorized() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        when(authentication.isAuthenticated()).thenReturn(false);

        AuthServiceException exception = assertThrows(
                AuthServiceException.class,
                () -> authController.updateMyProfile(authentication, request)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());

        verifyNoInteractions(userservice);
    }

    @Test
    void updateMyProfile_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        AuthServiceException exception =
                new AuthServiceException("Update failed", HttpStatus.BAD_REQUEST);

        when(userservice.updateMyProfile("test@gmail.com", request))
                .thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.updateMyProfile(authentication, request)
        );

        assertSame(exception, thrown);
    }

    @Test
    void updateMyProfile_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test@gmail.com");

        RuntimeException exception =
                new RuntimeException("Database error");

        when(userservice.updateMyProfile("test@gmail.com", request))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.updateMyProfile(authentication, request)
        );

        assertSame(exception, thrown);
    }
    
    @Test
    void createDeliveryAgent_ShouldReturnCreated() {

        CreateDeliveryAgentRequest request =
                new CreateDeliveryAgentRequest();

        UserResponse agent = new UserResponse();
        agent.setId(2L);
        agent.setName("Delivery Agent");
        agent.setEmail("agent@gmail.com");
        agent.setRole(Role.Delivery_Agent);

        when(userservice.createDeliveryAgent(request))
                .thenReturn(agent);

        ResponseEntity<UserResponse> response =
                authController.createDeliveryAgent(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(agent, response.getBody());

        verify(userservice).createDeliveryAgent(request);
    }

    @Test
    void createDeliveryAgent_WhenRuntimeExceptionOccurs_ShouldRethrow() {

        CreateDeliveryAgentRequest request =
                new CreateDeliveryAgentRequest();

        RuntimeException exception =
                new RuntimeException("Email already exists!");

        when(userservice.createDeliveryAgent(request))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.createDeliveryAgent(request)
        );

        assertSame(exception, thrown);
    }

    @Test
    void getAllDeliveryAgents_ShouldReturnAgents() {

        UserResponse agent = new UserResponse();
        agent.setId(2L);
        agent.setName("Delivery Agent");
        agent.setEmail("agent@gmail.com");
        agent.setRole(Role.Delivery_Agent);

        when(userservice.getAllUsersByRole(Role.Delivery_Agent))
                .thenReturn(List.of(agent));

        ResponseEntity<List<UserResponse>> response =
                authController.getAllDeliveryAgents();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        assertEquals(agent, response.getBody().get(0));

        verify(userservice).getAllUsersByRole(Role.Delivery_Agent);
    }

    @Test
    void getAllDeliveryAgents_WhenAuthServiceExceptionOccurs_ShouldRethrow() {

        AuthServiceException exception =
                new AuthServiceException("Unable to retrieve agents", HttpStatus.INTERNAL_SERVER_ERROR);

        when(userservice.getAllUsersByRole(Role.Delivery_Agent))
                .thenThrow(exception);

        AuthServiceException thrown = assertThrows(
                AuthServiceException.class,
                () -> authController.getAllDeliveryAgents()
        );

        assertSame(exception, thrown);
    }

    @Test
    void getAllDeliveryAgents_WhenUnexpectedExceptionOccurs_ShouldRethrow() {

        RuntimeException exception =
                new RuntimeException("Database error");

        when(userservice.getAllUsersByRole(Role.Delivery_Agent))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.getAllDeliveryAgents()
        );

        assertSame(exception, thrown);
    }

    @Test
    void getDeliveryAgentById_ShouldReturnAgent() {

        UserResponse agent = new UserResponse();
        agent.setId(2L);
        agent.setName("Delivery Agent");
        agent.setEmail("agent@gmail.com");
        agent.setRole(Role.Delivery_Agent);

        when(userservice.getDeliveryAgentById(2L))
                .thenReturn(agent);

        ResponseEntity<UserResponse> response =
                authController.getDeliveryAgentById(2L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(agent, response.getBody());

        verify(userservice).getDeliveryAgentById(2L);
    }

    @Test
    void getDeliveryAgentById_WhenServiceThrowsException_ShouldPropagate() {

        RuntimeException exception =
                new RuntimeException("Delivery agent not found");

        when(userservice.getDeliveryAgentById(99L))
                .thenThrow(exception);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> authController.getDeliveryAgentById(99L)
        );

        assertSame(exception, thrown);
    }
}
