
package com.example.OrderService.Controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import lombok.RequiredArgsConstructor;

import com.example.OrderService.Dto.CartRequest;
import com.example.OrderService.Dto.CartResponse;
import com.example.OrderService.Service.CartService;

@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private static final Logger log =
            LoggerFactory.getLogger(CartController.class);

    private final CartService cartService;

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addToCart(
            @RequestBody CartRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received add-to-cart request. Customer={}, PlantId={}, Quantity={}",
                jwt.getSubject(), request.getPlantId(), request.getQuantity());

        CartResponse response = cartService.addToCart(request, jwt);

        log.info("Add-to-cart request completed. Customer={}", jwt.getSubject());

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received get-cart request. Customer={}", jwt.getSubject());

        CartResponse response = cartService.getCart(jwt);

        log.info("Cart retrieved successfully. Customer={}", jwt.getSubject());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/items/{plantId}")
    public ResponseEntity<CartResponse> updateQuantity(
            @PathVariable Long plantId,
            @RequestParam Integer quantity,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received update-cart-quantity request. Customer={}, PlantId={}, Quantity={}",
                jwt.getSubject(), plantId, quantity);

        CartResponse response =
                cartService.updateQuantity(plantId, quantity, jwt);

        log.info("Cart quantity update completed. Customer={}, PlantId={}",
                jwt.getSubject(), plantId);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/items/{plantId}")
    public ResponseEntity<CartResponse> removeFromCart(
            @PathVariable Long plantId,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received remove-from-cart request. Customer={}, PlantId={}",
                jwt.getSubject(), plantId);

        CartResponse response = cartService.removeFromCart(plantId, jwt);

        log.info("Remove-from-cart request completed. Customer={}, PlantId={}",
                jwt.getSubject(), plantId);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping
    public ResponseEntity<Void> clearCart(
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received clear-cart request. Customer={}", jwt.getSubject());

        cartService.clearCart(jwt);

        log.info("Cart cleared successfully. Customer={}", jwt.getSubject());

        return ResponseEntity.noContent().build();
    }
}
