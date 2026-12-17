
package com.example.OrderService.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.Dto.UserResponse;

@FeignClient(
    name = "AUTH-SERVICE",
    url = "${auth.service.url}"
)
public interface AuthClient {

    @GetMapping("/auth/profile")
    UserProfileResponse getMyProfile(
        @RequestHeader("Authorization") String token
    );

    @GetMapping("/auth/admin/delivery-agents/{id}")
    UserResponse getDeliveryAgentById(
        @RequestHeader("Authorization") String token,
        @PathVariable("id") Long id
    );
}
