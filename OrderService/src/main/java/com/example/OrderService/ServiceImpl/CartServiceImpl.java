
package com.example.OrderService.ServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.CartItemResponse;
import com.example.OrderService.Dto.CartRequest;
import com.example.OrderService.Dto.CartResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Entity.Cart;
import com.example.OrderService.Entity.CartItem;
import com.example.OrderService.Repository.CartItemRepository;
import com.example.OrderService.Repository.CartRepository;
import com.example.OrderService.Service.CartService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CartServiceImpl implements CartService {

    private static final Logger log =
            LoggerFactory.getLogger(CartServiceImpl.class);

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderClientService orderClientService;
    
    private String getCustomerEmail(Jwt jwt) {

        String email = jwt.getSubject();

        if (email == null || email.isBlank()) {
            log.error("Customer email not found in JWT");
            throw new OrderServiceException("Customer email not found",HttpStatus.BAD_REQUEST);
        }

        log.debug("Customer authenticated. Email={}", email);

        return email;
    }

    private PlantResponse getPlant(Long plantId, Jwt jwt) {

        log.info("Fetching plant details. PlantId={}", plantId);

        String token = "Bearer " + jwt.getTokenValue();

        PlantResponse plant =
        		orderClientService.getProductById(token, plantId);

        if (plant == null) {
            log.error("Plant not found. PlantId={}", plantId);
            throw new OrderServiceException("Plant not found",HttpStatus.NOT_FOUND);
        }

        log.info("Plant details retrieved. PlantId={}, Name={}, Stock={}",
                plantId, plant.getPlantName(), plant.getStock());

        return plant;
    }

    private Cart getOrCreateCart(String customerEmail) {

        log.info("Finding or creating cart. Customer={}", customerEmail);

        return cartRepository.findByCustomerEmail(customerEmail)
                .orElseGet(() -> {

                    LocalDateTime now = LocalDateTime.now();

                    Cart cart = Cart.builder()
                            .customerEmail(customerEmail)
                            .createdAt(now)
                            .updatedAt(now)
                            .items(new ArrayList<>())
                            .build();

                    Cart savedCart = cartRepository.save(cart);

                    log.info("New cart created. CartId={}, Customer={}",
                            savedCart.getId(), customerEmail);

                    return savedCart;
                });
    }

    @Override
    public CartResponse addToCart(CartRequest request, Jwt jwt) {

        log.info("Adding plant to cart. PlantId={}, Quantity={}",
                request.getPlantId(), request.getQuantity());

        if (request.getPlantId() == null) {
            log.error("Cannot add plant to cart. PlantId is null");
            throw new OrderServiceException("Plant ID is required",HttpStatus.NOT_FOUND);
        }

        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            log.error("Invalid cart quantity. Quantity={}", request.getQuantity());
            throw new OrderServiceException("Quantity must be greater than zero",HttpStatus.BAD_REQUEST);
        }

        String customerEmail = getCustomerEmail(jwt);

        PlantResponse plant = getPlant(request.getPlantId(), jwt);

        if (plant.getStock() == null || plant.getStock() <= 0) {
            log.warn("Plant is out of stock. PlantId={}", request.getPlantId());
            throw new OrderServiceException("Plant is out of stock",HttpStatus.CONFLICT);
        }

        Cart cart = getOrCreateCart(customerEmail);

        CartItem cartItem = cartItemRepository
                .findByCartIdAndPlantId(cart.getId(), request.getPlantId())
                .orElse(null);

        int existingQuantity =
                cartItem == null ? 0 : cartItem.getQuantity();

        int newQuantity = existingQuantity + request.getQuantity();

        log.info("Cart quantity calculation. CartId={}, PlantId={}, ExistingQuantity={}, NewQuantity={}, AvailableStock={}",
                cart.getId(),
                request.getPlantId(),
                existingQuantity,
                newQuantity,
                plant.getStock());

        if (newQuantity > plant.getStock()) {
            log.warn("Insufficient stock for cart update. PlantId={}, RequestedQuantity={}, AvailableStock={}",
                    request.getPlantId(), newQuantity, plant.getStock());

            throw new OrderServiceException(
                    "Insufficient stock. Available stock: " + plant.getStock(),
                    HttpStatus.CONFLICT
            );
        }

        if (cartItem == null) {

            log.info("Creating new cart item. CartId={}, PlantId={}",
                    cart.getId(), request.getPlantId());

            cartItem = CartItem.builder()
                    .cart(cart)
                    .plantId(request.getPlantId())
                    .quantity(newQuantity)
                    .build();

        } else {

            log.info("Updating existing cart item. CartId={}, PlantId={}",
                    cart.getId(), request.getPlantId());

            cartItem.setQuantity(newQuantity);
        }

        cartItemRepository.save(cartItem);

        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);

        log.info("Plant successfully added to cart. CartId={}, PlantId={}, Quantity={}",
                cart.getId(), request.getPlantId(), newQuantity);

        return buildCartResponse(cart, jwt);
    }

    @Override
    @Transactional(readOnly = true)
    public CartResponse getCart(Jwt jwt) {

        String customerEmail = getCustomerEmail(jwt);

        log.info("Fetching cart. Customer={}", customerEmail);

        Cart cart = cartRepository
                .findByCustomerEmail(customerEmail)
                .orElse(null);

        if (cart == null) {

            log.info("Cart not found. Returning empty cart. Customer={}",
                    customerEmail);

            return CartResponse.builder()
                    .cartId(null)
                    .customerEmail(customerEmail)
                    .items(new ArrayList<>())
                    .totalAmount(0.0)
                    .build();
        }

        log.info("Cart found. CartId={}", cart.getId());

        return buildCartResponse(cart, jwt);
    }

    @Override
    public CartResponse updateQuantity(
            Long plantId, Integer quantity, Jwt jwt) {

        log.info("Updating cart quantity. PlantId={}, Quantity={}",
                plantId, quantity);

        if (quantity == null || quantity <= 0) {
            log.error("Invalid quantity provided. PlantId={}, Quantity={}",
                    plantId, quantity);

            throw new OrderServiceException(
                    "Quantity must be greater than zero",
                    HttpStatus.BAD_REQUEST
            );
        }

        String customerEmail = getCustomerEmail(jwt);

        Cart cart = cartRepository
                .findByCustomerEmail(customerEmail)
                .orElseThrow(() -> {
                    log.error("Cart not found. Customer={}", customerEmail);
                    return new OrderServiceException("Cart not found",HttpStatus.NOT_FOUND);
                });

        CartItem cartItem = cartItemRepository
                .findByCartIdAndPlantId(cart.getId(), plantId)
                .orElseThrow(() -> {
                    log.error("Plant not found in cart. CartId={}, PlantId={}",
                            cart.getId(), plantId);
                    return new OrderServiceException("Plant not found in cart",HttpStatus.NOT_FOUND);
                });

        PlantResponse plant = getPlant(plantId, jwt);

        if (plant.getStock() == null || quantity > plant.getStock()) {
            log.warn("Insufficient stock for quantity update. PlantId={}, RequestedQuantity={}, AvailableStock={}",
                    plantId, quantity, plant.getStock());

            throw new OrderServiceException(
                    "Insufficient stock. Available stock: " + plant.getStock(),
                    HttpStatus.CONFLICT
            );
        }

        cartItem.setQuantity(quantity);

        cartItemRepository.save(cartItem);

        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);

        log.info("Cart quantity updated successfully. CartId={}, PlantId={}, Quantity={}",
                cart.getId(), plantId, quantity);

        return buildCartResponse(cart, jwt);
    }

    @Override
    public CartResponse removeFromCart(Long plantId, Jwt jwt) {

        log.info("Removing plant from cart. PlantId={}", plantId);

        String customerEmail = getCustomerEmail(jwt);

        Cart cart = cartRepository
                .findByCustomerEmail(customerEmail)
                .orElseThrow(() -> {
                    log.error("Cart not found. Customer={}", customerEmail);
                    return new OrderServiceException("Cart not found",HttpStatus.NOT_FOUND);
                });

        CartItem cartItem = cartItemRepository
                .findByCartIdAndPlantId(cart.getId(), plantId)
                .orElseThrow(() -> {
                    log.error("Plant not found in cart. CartId={}, PlantId={}",
                            cart.getId(), plantId);
                    return new OrderServiceException("Plant not found in cart",HttpStatus.NOT_FOUND);
                });

        cartItemRepository.delete(cartItem);

        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);

        log.info("Plant removed from cart successfully. CartId={}, PlantId={}",
                cart.getId(), plantId);

        return buildCartResponse(cart, jwt);
    }

    @Override
    public void clearCart(Jwt jwt) {

        String customerEmail = getCustomerEmail(jwt);

        log.info("Clearing cart. Customer={}", customerEmail);

        Cart cart = cartRepository
                .findByCustomerEmail(customerEmail)
                .orElseThrow(() -> {
                    log.error("Cart not found. Customer={}", customerEmail);
                    return new OrderServiceException("Cart not found",HttpStatus.NOT_FOUND);
                });

        List<CartItem> cartItems =
                cartItemRepository.findByCartId(cart.getId());

        log.info("Deleting {} cart item(s). CartId={}",
                cartItems.size(), cart.getId());

        cartItemRepository.deleteAll(cartItems);

        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);

        log.info("Cart cleared successfully. CartId={}, Customer={}",
                cart.getId(), customerEmail);
    }

    private CartResponse buildCartResponse(Cart cart, Jwt jwt) {

        log.debug("Building cart response. CartId={}", cart.getId());

        List<CartItem> cartItems =
                cartItemRepository.findByCartId(cart.getId());

        List<CartItemResponse> responseItems = new ArrayList<>();

        double totalAmount = 0.0;

        for (CartItem item : cartItems) {

            log.debug("Building cart item response. PlantId={}, Quantity={}",
                    item.getPlantId(), item.getQuantity());

            PlantResponse plant = getPlant(item.getPlantId(), jwt);

            double subtotal = plant.getPrice() * item.getQuantity();

            totalAmount += subtotal;

            CartItemResponse response = CartItemResponse.builder()
                    .plantId(item.getPlantId())
                    .plantName(plant.getPlantName())
                    .imageUrl(plant.getImageUrl())
                    .price(plant.getPrice())
                    .stock(plant.getStock())
                    .quantity(item.getQuantity())
                    .subtotal(subtotal)
                    .build();

            responseItems.add(response);
        }

        log.info("Cart response built. CartId={}, ItemCount={}, TotalAmount={}",
                cart.getId(), responseItems.size(), totalAmount);

        return CartResponse.builder()
                .cartId(cart.getId())
                .customerEmail(cart.getCustomerEmail())
                .items(responseItems)
                .totalAmount(totalAmount)
                .build();
    }
}
