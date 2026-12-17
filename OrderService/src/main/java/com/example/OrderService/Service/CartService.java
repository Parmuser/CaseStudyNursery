package com.example.OrderService.Service;


import org.springframework.security.oauth2.jwt.Jwt;

import com.example.OrderService.Dto.CartRequest;
import com.example.OrderService.Dto.CartResponse;

public interface CartService {

    CartResponse addToCart(CartRequest request, Jwt jwt);

    CartResponse getCart(Jwt jwt);

    CartResponse updateQuantity(Long plantId, Integer quantity, Jwt jwt);

    CartResponse removeFromCart(Long plantId, Jwt jwt);

    void clearCart(Jwt jwt);
}