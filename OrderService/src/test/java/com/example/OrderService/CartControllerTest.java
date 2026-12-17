package com.example.OrderService;

import com.example.OrderService.Controller.CartController;
import com.example.OrderService.Dto.CartRequest;
import com.example.OrderService.Dto.CartResponse;
import com.example.OrderService.Service.CartService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartControllerTest {

    @Mock
    private CartService cartService;

    @InjectMocks
    private CartController cartController;

    private Jwt jwt;
    private CartResponse cartResponse;

    @BeforeEach
    void setUp() {
        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("customer@test.com")
                .build();

        cartResponse = mock(CartResponse.class);
    }

    @Test
    void addToCart_ShouldReturnCartResponse() {

        CartRequest request = mock(CartRequest.class);

        when(request.getPlantId()).thenReturn(10L);
        when(request.getQuantity()).thenReturn(2);

        when(cartService.addToCart(request, jwt))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.addToCart(request, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).addToCart(request, jwt);
    }

    @Test
    void getCart_ShouldReturnCartResponse() {

        when(cartService.getCart(jwt))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.getCart(jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).getCart(jwt);
    }

    @Test
    void updateQuantity_ShouldReturnUpdatedCart() {

        Long plantId = 10L;
        Integer quantity = 5;

        when(cartService.updateQuantity(plantId, quantity, jwt))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.updateQuantity(plantId, quantity, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).updateQuantity(plantId, quantity, jwt);
    }

    @Test
    void removeFromCart_ShouldReturnUpdatedCart() {

        Long plantId = 10L;

        when(cartService.removeFromCart(plantId, jwt))
                .thenReturn(cartResponse);

        ResponseEntity<CartResponse> response =
                cartController.removeFromCart(plantId, jwt);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(cartResponse, response.getBody());

        verify(cartService).removeFromCart(plantId, jwt);
    }

    @Test
    void clearCart_ShouldReturnNoContent() {

        ResponseEntity<Void> response =
                cartController.clearCart(jwt);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        verify(cartService).clearCart(jwt);
    }
}

