
package com.example.Auth.ServiceImpl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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
import com.example.Auth.Service.UserService;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final Logger log =
            LoggerFactory.getLogger(UserServiceImpl.class);

    private final AuthenticationManager authenticationManager;
    private final UserRepository repo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtservice;

    @PostConstruct
    public void createAdmin() {

        if (repo.findByEmail("admin@gmail.com").isPresent()) {
            log.info("Default Admin already exists");
            return;
        }

        User admin = new User();
        admin.setName("Admin");
        admin.setEmail("admin@gmail.com");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setRole(Role.Admin);

        repo.save(admin);

        log.info("Default Admin created successfully");
    }

    @Override
    public User userRegister(RegisterRequest request) {

        log.info("Processing user registration");

        if (repo.findByEmail(request.getEmail()).isPresent()) {
            log.warn("User registration rejected: email already exists");
            throw new RuntimeException("User Already Exist !");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.User);

        User savedUser = repo.save(user);

        log.info("User registered successfully. User ID: {}",
                savedUser.getId());

        return savedUser;
    }

    @Override
    public String UserLogin(LoginRequest loginrequest) {

        log.info("Processing login request");

        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                loginrequest.getEmail(),
                loginrequest.getPassword()
            )
        );

        User user = repo.findByEmail(loginrequest.getEmail())
            .orElseThrow(() -> new RuntimeException("User not found"));

        log.info("User login successful. User ID: {}", user.getId());

        return jwtservice.generateToken(
            user.getEmail(),
            user.getRole()
        );
    }

    @Override
    public List<UserResponse> getAllUsersByRole(Role role) {

        log.info("Retrieving users for role: {}", role);

        List<User> users = repo.findByRole(role);

        log.info("Retrieved {} users for role: {}", users.size(), role);

        return users.stream()
            .map(user -> {
                UserResponse response = new UserResponse();

                response.setId(user.getId());
                response.setName(user.getName());
                response.setEmail(user.getEmail());
                response.setRole(user.getRole());

                return response;
            })
            .toList();
    }

    @Override
    public UserResponse createDeliveryAgent(
            CreateDeliveryAgentRequest request) {

        log.info("Processing delivery agent creation request");

        if (repo.findByEmail(request.getEmail()).isPresent()) {
            log.warn("Delivery agent creation rejected: email already exists");
            throw new RuntimeException("Email already exists!");
        }

        User agent = new User();

        agent.setName(request.getName());
        agent.setEmail(request.getEmail());
        agent.setPassword(passwordEncoder.encode(request.getPassword()));
        agent.setPhoneNumber(request.getPhoneNumber());
        agent.setRole(Role.Delivery_Agent);

        User savedAgent = repo.save(agent);

        UserResponse response = new UserResponse();
        response.setId(savedAgent.getId());
        response.setName(savedAgent.getName());
        response.setEmail(savedAgent.getEmail());
        response.setRole(savedAgent.getRole());

        log.info("Delivery agent created successfully. User ID: {}",
                savedAgent.getId());

        return response;
    }

    @Override
    public UserProfileResponse getMyProfile(String email) {

        log.info("Retrieving user profile");

        User user = repo.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("User not found"));

        log.info("User profile retrieved successfully. User ID: {}",
                user.getId());

        return mapToProfileResponse(user);
    }

    @Override
    public UserProfileResponse updateMyProfile(
            String email,
            UpdateProfileRequest request) {

        log.info("Processing profile update");

        User user = repo.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("User not found"));

        user.setName(request.getName());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setDateOfBirth(request.getDateOfBirth());
        user.setAddressLine1(request.getAddressLine1());
        user.setAddressLine2(request.getAddressLine2());
        user.setCity(request.getCity());
        user.setState(request.getState());
        user.setPinCode(request.getPinCode());
        user.setCountry(request.getCountry());

        User updatedUser = repo.save(user);

        log.info("User profile updated successfully. User ID: {}",
                updatedUser.getId());

        return mapToProfileResponse(updatedUser);
    }

    private UserProfileResponse mapToProfileResponse(User user) {

        UserProfileResponse response = new UserProfileResponse();

        response.setId(user.getId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole());
        response.setPhoneNumber(user.getPhoneNumber());
        response.setDateOfBirth(user.getDateOfBirth());
        response.setAddressLine1(user.getAddressLine1());
        response.setAddressLine2(user.getAddressLine2());
        response.setCity(user.getCity());
        response.setState(user.getState());
        response.setPinCode(user.getPinCode());
        response.setCountry(user.getCountry());
        response.setCreatedAt(user.getCreatedAt());
        response.setUpdatedAt(user.getUpdatedAt());

        return response;
    }
    

@Override
public UserResponse getDeliveryAgentById(Long id) {

    log.info("Validating delivery agent. User ID: {}", id);

    User agent = repo.findById(id)
        .orElseThrow(() ->
            new RuntimeException("Delivery agent not found")
        );

    if (agent.getRole() != Role.Delivery_Agent) {
        log.warn(
            "User ID {} cannot be assigned because the user is not a delivery agent",
            id
        );

        throw new RuntimeException(
            "Selected user is not a delivery agent"
        );
    }

    UserResponse response = new UserResponse();
    response.setId(agent.getId());
    response.setName(agent.getName());
    response.setEmail(agent.getEmail());
    response.setRole(agent.getRole());

    log.info(
        "Delivery agent validated successfully. User ID: {}",
        agent.getId()
    );

    return response;
}

}
