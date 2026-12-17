package com.example.Auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.Auth.Dto.CreateDeliveryAgentRequest;
import com.example.Auth.Dto.LoginRequest;
import com.example.Auth.Dto.RegisterRequest;
import com.example.Auth.Dto.UpdateProfileRequest;
import com.example.Auth.Dto.UserProfileResponse;
import com.example.Auth.Dto.UserResponse;
import com.example.Auth.Entity.Role;
import com.example.Auth.Entity.User;
import com.example.Auth.Repository.UserRepository;
import com.example.Auth.Service.JwtService;
import com.example.Auth.ServiceImpl.UserServiceImpl;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository repo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtservice;

    @InjectMocks
    private UserServiceImpl userService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setName("Test User");
        user.setEmail("test@gmail.com");
        user.setPassword("encodedPassword");
        user.setRole(Role.User);
    }

    @Test
    void createAdmin_WhenAdminDoesNotExist_ShouldCreateAdmin() {

        when(repo.findByEmail("admin@gmail.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("admin123"))
                .thenReturn("encodedAdminPassword");

        userService.createAdmin();

        verify(repo).save(any(User.class));
        verify(passwordEncoder).encode("admin123");
    }

    @Test
    void createAdmin_WhenAdminAlreadyExists_ShouldNotCreateAdmin() {

        when(repo.findByEmail("admin@gmail.com"))
                .thenReturn(Optional.of(user));

        userService.createAdmin();

        verify(repo, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void userRegister_ShouldRegisterUserSuccessfully() {

        RegisterRequest request = new RegisterRequest();
        request.setName("Test User");
        request.setEmail("test@gmail.com");
        request.setPassword("password123");

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(request.getPassword()))
                .thenReturn("encodedPassword");

        when(repo.save(any(User.class)))
                .thenReturn(user);

        User result = userService.userRegister(request);

        assertNotNull(result);
        assertEquals(user.getId(), result.getId());

        verify(repo).save(any(User.class));
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void userRegister_WhenEmailAlreadyExists_ShouldThrowException() {

        RegisterRequest request = new RegisterRequest();
        request.setEmail("test@gmail.com");

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.userRegister(request)
        );

        assertEquals("User Already Exist !", exception.getMessage());

        verify(repo, never()).save(any(User.class));
    }

    @Test
    void userLogin_ShouldLoginSuccessfully() {

        LoginRequest request = new LoginRequest();
        request.setEmail("test@gmail.com");
        request.setPassword("password123");

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(jwtservice.generateToken(user.getEmail(), user.getRole()))
                .thenReturn("jwt-token");

        String result = userService.UserLogin(request);

        assertEquals("jwt-token", result);

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );

        verify(jwtservice).generateToken(user.getEmail(), user.getRole());
    }

    @Test
    void userLogin_WhenUserDoesNotExist_ShouldThrowException() {

        LoginRequest request = new LoginRequest();
        request.setEmail("missing@gmail.com");
        request.setPassword("password123");

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.UserLogin(request)
        );

        assertEquals("User not found", exception.getMessage());

        verify(jwtservice, never()).generateToken(anyString(), any());
    }

    @Test
    void userLogin_WhenAuthenticationFails_ShouldPropagateException() {

        LoginRequest request = new LoginRequest();
        request.setEmail("test@gmail.com");
        request.setPassword("wrongPassword");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new RuntimeException("Authentication failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.UserLogin(request)
        );

        assertEquals("Authentication failed", exception.getMessage());

        verify(repo, never()).findByEmail(anyString());
    }

    @Test
    void getAllUsersByRole_ShouldReturnUsers() {

        when(repo.findByRole(Role.User))
                .thenReturn(List.of(user));

        List<UserResponse> result =
                userService.getAllUsersByRole(Role.User);

        assertEquals(1, result.size());
        assertEquals(user.getId(), result.get(0).getId());
        assertEquals(user.getName(), result.get(0).getName());
        assertEquals(user.getEmail(), result.get(0).getEmail());
        assertEquals(user.getRole(), result.get(0).getRole());
    }

    @Test
    void getAllUsersByRole_WhenNoUsersExist_ShouldReturnEmptyList() {

        when(repo.findByRole(Role.User))
                .thenReturn(List.of());

        List<UserResponse> result =
                userService.getAllUsersByRole(Role.User);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
    
    @Test
    void createDeliveryAgent_ShouldCreateAgentSuccessfully() {

        CreateDeliveryAgentRequest request =
                new CreateDeliveryAgentRequest();

        request.setName("Delivery Agent");
        request.setEmail("agent@gmail.com");
        request.setPassword("password123");
        request.setPhoneNumber("9876543210");

        User savedAgent = new User();
        savedAgent.setId(2L);
        savedAgent.setName(request.getName());
        savedAgent.setEmail(request.getEmail());
        savedAgent.setRole(Role.Delivery_Agent);

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(request.getPassword()))
                .thenReturn("encodedPassword");

        when(repo.save(any(User.class)))
                .thenReturn(savedAgent);

        UserResponse result = userService.createDeliveryAgent(request);

        assertNotNull(result);
        assertEquals(2L, result.getId());
        assertEquals("Delivery Agent", result.getName());
        assertEquals("agent@gmail.com", result.getEmail());
        assertEquals(Role.Delivery_Agent, result.getRole());

        verify(repo).save(any(User.class));
    }

    @Test
    void createDeliveryAgent_WhenEmailExists_ShouldThrowException() {

        CreateDeliveryAgentRequest request =
                new CreateDeliveryAgentRequest();

        request.setEmail("agent@gmail.com");

        when(repo.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.createDeliveryAgent(request)
        );

        assertEquals("Email already exists!", exception.getMessage());

        verify(repo, never()).save(any(User.class));
    }

    @Test
    void getMyProfile_ShouldReturnUserProfile() {

        when(repo.findByEmail("test@gmail.com"))
                .thenReturn(Optional.of(user));

        UserProfileResponse result =
                userService.getMyProfile("test@gmail.com");

        assertNotNull(result);
        assertEquals(user.getId(), result.getId());
        assertEquals(user.getName(), result.getName());
        assertEquals(user.getEmail(), result.getEmail());
        assertEquals(user.getRole(), result.getRole());
    }

    @Test
    void getMyProfile_WhenUserDoesNotExist_ShouldThrowException() {

        when(repo.findByEmail("missing@gmail.com"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.getMyProfile("missing@gmail.com")
        );

        assertEquals("User not found", exception.getMessage());
    }

    @Test
    void updateMyProfile_ShouldUpdateProfileSuccessfully() {

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("Updated Name");
        request.setPhoneNumber("9999999999");
        request.setAddressLine1("Address 1");
        request.setAddressLine2("Address 2");
        request.setCity("Bangalore");
        request.setState("Karnataka");
        request.setPinCode("560001");
        request.setCountry("India");

        when(repo.findByEmail("test@gmail.com"))
                .thenReturn(Optional.of(user));

        when(repo.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileResponse result =
                userService.updateMyProfile("test@gmail.com", request);

        assertNotNull(result);
        assertEquals("Updated Name", result.getName());
        assertEquals("9999999999", result.getPhoneNumber());
        assertEquals("Address 1", result.getAddressLine1());
        assertEquals("Bangalore", result.getCity());
        assertEquals("Karnataka", result.getState());
        assertEquals("560001", result.getPinCode());
        assertEquals("India", result.getCountry());

        verify(repo).save(user);
    }

    @Test
    void updateMyProfile_WhenUserDoesNotExist_ShouldThrowException() {

        UpdateProfileRequest request = new UpdateProfileRequest();

        when(repo.findByEmail("missing@gmail.com"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.updateMyProfile("missing@gmail.com", request)
        );

        assertEquals("User not found", exception.getMessage());

        verify(repo, never()).save(any(User.class));
    }
    
    @Test
    void getDeliveryAgentById_ShouldReturnAgentSuccessfully() {

        User agent = new User();
        agent.setId(2L);
        agent.setName("Delivery Agent");
        agent.setEmail("agent@gmail.com");
        agent.setRole(Role.Delivery_Agent);

        when(repo.findById(2L))
                .thenReturn(Optional.of(agent));

        UserResponse result = userService.getDeliveryAgentById(2L);

        assertNotNull(result);
        assertEquals(2L, result.getId());
        assertEquals("Delivery Agent", result.getName());
        assertEquals("agent@gmail.com", result.getEmail());
        assertEquals(Role.Delivery_Agent, result.getRole());
    }

    @Test
    void getDeliveryAgentById_WhenAgentDoesNotExist_ShouldThrowException() {

        when(repo.findById(99L))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.getDeliveryAgentById(99L)
        );

        assertEquals("Delivery agent not found", exception.getMessage());
    }

    @Test
    void getDeliveryAgentById_WhenUserIsNotDeliveryAgent_ShouldThrowException() {

        when(repo.findById(1L))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.getDeliveryAgentById(1L)
        );

        assertEquals(
                "Selected user is not a delivery agent",
                exception.getMessage()
        );
    }
}

