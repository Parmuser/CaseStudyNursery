package com.example.OrderService;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.CartItemResponse;
import com.example.OrderService.Dto.CartRequest;
import com.example.OrderService.Dto.CartResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Entity.Cart;
import com.example.OrderService.Entity.CartItem;
import com.example.OrderService.Repository.CartItemRepository;
import com.example.OrderService.Repository.CartRepository;
import com.example.OrderService.ServiceImpl.CartServiceImpl;
import com.example.OrderService.ServiceImpl.OrderClientService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private OrderClientService orderClientService;

    @InjectMocks
    private CartServiceImpl cartService;

    private Jwt jwt;

    private final String email = "customer@test.com";
    private final String token = "test-token";

    @BeforeEach
    void setUp() {
        jwt = Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject(email)
                .build();
    }

    private PlantResponse createPlant(Long id, String name,
                                      Double price, Integer stock) {
        PlantResponse plant = new PlantResponse();
        plant.setId(id);
        plant.setPlantName(name);
        plant.setPrice(price);
        plant.setStock(stock);
        plant.setImageUrl("plant-image.jpg");
        return plant;
    }

    private Cart createCart(Long id) {
        return Cart.builder()
                .id(id)
                .customerEmail(email)
                .items(new java.util.ArrayList<>())
                .build();
    }

    private CartItem createCartItem(Cart cart, Long plantId, Integer quantity) {
        return CartItem.builder()
                .id(1L)
                .cart(cart)
                .plantId(plantId)
                .quantity(quantity)
                .build();
    }

    private CartRequest createRequest(Long plantId, Integer quantity) {
        CartRequest request = new CartRequest();
        request.setPlantId(plantId);
        request.setQuantity(quantity);
        return request;
    }

    private void mockPlant(Long plantId, PlantResponse plant) {
        when(orderClientService.getProductById(
                "Bearer " + token, plantId))
                .thenReturn(plant);
    }


    @Test
    void addToCart_WhenPlantIdIsNull_ShouldThrowException() {
        CartRequest request = createRequest(null, 2);

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void addToCart_WhenQuantityIsNull_ShouldThrowException() {
        CartRequest request = createRequest(10L, null);

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void addToCart_WhenQuantityIsZero_ShouldThrowException() {
        CartRequest request = createRequest(10L, 0);

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void addToCart_WhenQuantityIsNegative_ShouldThrowException() {
        CartRequest request = createRequest(10L, -1);

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void addToCart_WhenPlantDoesNotExist_ShouldThrowException() {
        CartRequest request = createRequest(10L, 2);

        mockPlant(10L, null);

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verify(cartRepository, never()).save(any());
    }

    @Test
    void addToCart_WhenPlantHasNoStock_ShouldThrowException() {
        CartRequest request = createRequest(10L, 2);

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 0));

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verify(cartRepository, never()).save(any());
    }

    @Test
    void addToCart_WhenPlantStockIsNull_ShouldThrowException() {
        CartRequest request = createRequest(10L, 2);

        mockPlant(10L, createPlant(10L, "Rose", 100.0, null));

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verify(cartRepository, never()).save(any());
    }

    @Test
    void addToCart_WhenNewCartItem_ShouldCreateCartAndItem() {
        CartRequest request = createRequest(10L, 2);
        PlantResponse plant = createPlant(10L, "Rose", 100.0, 10);

        Cart cart = createCart(1L);

        mockPlant(10L, plant);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.empty());

        when(cartRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> {
                    Cart saved = invocation.getArgument(0);
                    saved.setId(1L);
                    return saved;
                });

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.empty());

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(
                        createCartItem(cart, 10L, 2)));

        CartResponse response = cartService.addToCart(request, jwt);

        assertNotNull(response);
        assertEquals(1L, response.getCartId());
        assertEquals(email, response.getCustomerEmail());
        assertEquals(200.0, response.getTotalAmount());
        assertEquals(1, response.getItems().size());

        CartItemResponse item = response.getItems().get(0);
        assertEquals(10L, item.getPlantId());
        assertEquals("Rose", item.getPlantName());
        assertEquals(2, item.getQuantity());
        assertEquals(100.0, item.getPrice());
        assertEquals(200.0, item.getSubtotal());

        verify(cartItemRepository).save(any(CartItem.class));
        verify(cartRepository, times(2)).save(any(Cart.class));
    }

    @Test
    void addToCart_WhenCartAlreadyExists_ShouldReuseExistingCart() {
        CartRequest request = createRequest(10L, 2);
        Cart cart = createCart(1L);

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 10));

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.empty());

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(createCartItem(cart, 10L, 2)));

        CartResponse response = cartService.addToCart(request, jwt);

        assertNotNull(response);
        assertEquals(1L, response.getCartId());

        verify(cartRepository, times(1)).save(cart);
        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    void addToCart_WhenItemAlreadyExists_ShouldIncreaseQuantity() {
        CartRequest request = createRequest(10L, 3);
        Cart cart = createCart(1L);
        CartItem existingItem = createCartItem(cart, 10L, 2);

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 10));

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(existingItem));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(existingItem));

        CartResponse response = cartService.addToCart(request, jwt);

        assertEquals(5, existingItem.getQuantity());
        assertEquals(500.0, response.getTotalAmount());

        verify(cartItemRepository).save(existingItem);
    }

    @Test
    void addToCart_WhenRequestedQuantityExceedsStock_ShouldThrowException() {
        CartRequest request = createRequest(10L, 5);
        Cart cart = createCart(1L);
        CartItem existingItem = createCartItem(cart, 10L, 7);

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 10));

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(existingItem));

        assertThrows(OrderServiceException.class,
                () -> cartService.addToCart(request, jwt));

        verify(cartItemRepository, never()).save(any());
    }
    
    @Test
    void getCart_WhenCartDoesNotExist_ShouldReturnEmptyCart() {
        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.empty());

        CartResponse response = cartService.getCart(jwt);

        assertNotNull(response);
        assertNull(response.getCartId());
        assertEquals(email, response.getCustomerEmail());
        assertTrue(response.getItems().isEmpty());
        assertEquals(0.0, response.getTotalAmount());

        verifyNoInteractions(cartItemRepository, orderClientService);
    }

    @Test
    void getCart_WhenCartExists_ShouldReturnCartDetails() {
        Cart cart = createCart(1L);
        CartItem item = createCartItem(cart, 10L, 2);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(item));

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 10));

        CartResponse response = cartService.getCart(jwt);

        assertNotNull(response);
        assertEquals(1L, response.getCartId());
        assertEquals(1, response.getItems().size());
        assertEquals(200.0, response.getTotalAmount());
    }

    @Test
    void getCart_WhenCartHasNoItems_ShouldReturnZeroTotal() {
        Cart cart = createCart(1L);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of());

        CartResponse response = cartService.getCart(jwt);

        assertNotNull(response);
        assertTrue(response.getItems().isEmpty());
        assertEquals(0.0, response.getTotalAmount());

        verifyNoInteractions(orderClientService);
    }


    @Test
    void updateQuantity_WhenQuantityIsNull_ShouldThrowException() {
        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, null, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void updateQuantity_WhenQuantityIsZero_ShouldThrowException() {
        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, 0, jwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }

    @Test
    void updateQuantity_WhenCartDoesNotExist_ShouldThrowException() {
        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.empty());

        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, 2, jwt));

        verifyNoInteractions(orderClientService);
    }

    @Test
    void updateQuantity_WhenItemDoesNotExist_ShouldThrowException() {
        Cart cart = createCart(1L);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.empty());

        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, 2, jwt));

        verifyNoInteractions(orderClientService);
    }

    @Test
    void updateQuantity_WhenRequestedQuantityExceedsStock_ShouldThrowException() {
        Cart cart = createCart(1L);
        CartItem item = createCartItem(cart, 10L, 2);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(item));

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 5));

        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, 6, jwt));

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void updateQuantity_WhenStockIsNull_ShouldThrowException() {
        Cart cart = createCart(1L);
        CartItem item = createCartItem(cart, 10L, 2);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(item));

        mockPlant(10L, createPlant(10L, "Rose", 100.0, null));

        assertThrows(OrderServiceException.class,
                () -> cartService.updateQuantity(10L, 2, jwt));

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void updateQuantity_WhenValid_ShouldUpdateQuantity() {
        Cart cart = createCart(1L);
        CartItem item = createCartItem(cart, 10L, 2);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(item));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(item));

        mockPlant(10L, createPlant(10L, "Rose", 100.0, 10));

        CartResponse response = cartService.updateQuantity(10L, 5, jwt);

        assertEquals(5, item.getQuantity());
        assertEquals(500.0, response.getTotalAmount());

        verify(cartItemRepository).save(item);
        verify(cartRepository).save(cart);
    }

    @Test
    void removeFromCart_WhenCartDoesNotExist_ShouldThrowException() {
        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.empty());

        assertThrows(OrderServiceException.class,
                () -> cartService.removeFromCart(10L, jwt));

        verifyNoInteractions(orderClientService);
    }

    @Test
    void removeFromCart_WhenItemDoesNotExist_ShouldThrowException() {
        Cart cart = createCart(1L);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.empty());

        assertThrows(OrderServiceException.class,
                () -> cartService.removeFromCart(10L, jwt));

        verify(cartItemRepository, never()).delete(any());
    }

    @Test
    void removeFromCart_WhenItemExists_ShouldDeleteItem() {
        Cart cart = createCart(1L);
        CartItem item = createCartItem(cart, 10L, 2);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartIdAndPlantId(1L, 10L))
                .thenReturn(Optional.of(item));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of());

        CartResponse response = cartService.removeFromCart(10L, jwt);

        assertNotNull(response);
        assertTrue(response.getItems().isEmpty());
        assertEquals(0.0, response.getTotalAmount());

        verify(cartItemRepository).delete(item);
        verify(cartRepository).save(cart);
    }
    
    @Test
    void clearCart_WhenCartDoesNotExist_ShouldThrowException() {
        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.empty());

        assertThrows(OrderServiceException.class,
                () -> cartService.clearCart(jwt));

        verify(cartItemRepository, never()).deleteAll(anyList());
    }

    @Test
    void clearCart_WhenCartExists_ShouldDeleteAllItems() {
        Cart cart = createCart(1L);
        CartItem item1 = createCartItem(cart, 10L, 2);
        CartItem item2 = createCartItem(cart, 20L, 3);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(item1, item2));

        cartService.clearCart(jwt);

        verify(cartItemRepository).deleteAll(List.of(item1, item2));
        verify(cartRepository).save(cart);
    }

    @Test
    void clearCart_WhenCartHasNoItems_ShouldStillSaveCart() {
        Cart cart = createCart(1L);

        when(cartRepository.findByCustomerEmail(email))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of());

        cartService.clearCart(jwt);

        verify(cartItemRepository).deleteAll(List.of());
        verify(cartRepository).save(cart);
    }

    @Test
    void getCart_WhenJwtSubjectIsBlank_ShouldThrowException() {
        Jwt invalidJwt = Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject(" ")
                .build();

        assertThrows(OrderServiceException.class,
                () -> cartService.getCart(invalidJwt));

        verifyNoInteractions(cartRepository, cartItemRepository,
                orderClientService);
    }
}

