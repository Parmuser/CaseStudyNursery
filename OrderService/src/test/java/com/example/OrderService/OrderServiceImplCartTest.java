package com.example.OrderService;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.Entity.Cart;
import com.example.OrderService.Entity.CartItem;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderStatus;

import com.example.OrderService.Repository.CartItemRepository;
import com.example.OrderService.Repository.CartRepository;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.ServiceImpl.OrderClientService;
import com.example.OrderService.ServiceImpl.OrderSagaPersistenceService;
import com.example.OrderService.ServiceImpl.OrderServiceImpl;
import com.example.OrderService.ServiceImpl.SagaTrackingService;
import com.example.OrderService.Mapper.OrderMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplCartTest {

    @Mock
    private OrderRepository repo;

    @Mock
    private OrderMapper mapper;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private SagaTrackingService sagaTrackingService;

    @Mock
    private OrderSagaPersistenceService orderSagaPersistenceService;

    @Mock
    private OrderClientService orderClientService;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Jwt jwt;
    private UserProfileResponse profile;
    private PlantResponse plant;
    private Cart cart;
    private CartItem cartItem;


@BeforeEach
void setUp() {
    ReflectionTestUtils.setField(
            orderService,
            "internalServiceSecret",
            "test-secret"
    );

    jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .subject("customer@test.com")
            .build();

    profile = new UserProfileResponse();
    profile.setAddressLine1("10 Main Road");
    profile.setAddressLine2("Near Park");
    profile.setCity("Bangalore");
    profile.setState("Karnataka");
    profile.setPinCode("560001");
    profile.setCountry("India");

    plant = new PlantResponse();
    plant.setId(10L);
    plant.setPlantName("Rose");
    plant.setImageUrl("rose.jpg");
    plant.setPrice(100.0);
    plant.setStock(20);

    cart = mock(Cart.class);
    cartItem = mock(CartItem.class);
}


private void mockValidCartCheckout() {

    when(cart.getId()).thenReturn(1L);
    when(cartItem.getPlantId()).thenReturn(10L);
    when(cartItem.getQuantity()).thenReturn(2);

    when(orderClientService.getMyProfile("Bearer test-token"))
            .thenReturn(profile);

    when(cartRepository.findByCustomerEmail("customer@test.com"))
            .thenReturn(Optional.of(cart));

    when(cartItemRepository.findByCartId(1L))
            .thenReturn(List.of(cartItem));

    when(orderClientService.getProductById("Bearer test-token", 10L))
            .thenReturn(plant);

    when(orderSagaPersistenceService.saveOrderAndCreateSaga(any(Order.class)))
            .thenAnswer(invocation -> {
                Order order = invocation.getArgument(0);
                order.setId(100L);
                return order;
            });
}

    @Test
    void createOrderFromCart_shouldCreateOrderSuccessfully() {
        mockValidCartCheckout();

        OrderResponse expectedResponse = new OrderResponse();

        when(mapper.toResponse(any(Order.class)))
                .thenReturn(expectedResponse);

        OrderResponse actualResponse = orderService.createOrderFromCart(jwt);

        assertNotNull(actualResponse);
        assertSame(expectedResponse, actualResponse);

        verify(orderSagaPersistenceService)
                .saveOrderAndCreateSaga(argThat(order ->
                        order.getCustomerEmail().equals("customer@test.com")
                                && order.getDeliveryAddress().contains("10 Main Road")
                                && order.getStatus() == OrderStatus.PENDING_PAYMENT
                                && order.getTotalAmount() == 200.0
                                && order.getItems().size() == 1
                ));

        verify(orderClientService)
                .reserveStock(eq("test-secret"), any());

        verify(mapper).toResponse(any(Order.class));
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenJwtIsNull() {
        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(null)
        );

        verifyNoInteractions(cartRepository);
        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenCustomerEmailIsMissing() {

        Jwt invalidJwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("")
                .build();

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(invalidJwt)
        );

        verifyNoInteractions(cartRepository);
        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenProfileIsMissing() {

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verify(orderClientService).getMyProfile("Bearer test-token");
        verifyNoInteractions(cartRepository);
        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenCartDoesNotExist() {

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(profile);

        when(cartRepository.findByCustomerEmail("customer@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verify(orderSagaPersistenceService, never())
                .saveOrderAndCreateSaga(any(Order.class));
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenCartIsEmpty() {

        when(cart.getId()).thenReturn(1L);

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(profile);

        when(cartRepository.findByCustomerEmail("customer@test.com"))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of());

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }
    
    @Test
    void createOrderFromCart_shouldThrowExceptionWhenCartItemQuantityIsInvalid() {

        when(cart.getId()).thenReturn(1L);
        when(cartItem.getPlantId()).thenReturn(10L);

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(profile);

        when(cartRepository.findByCustomerEmail("customer@test.com"))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(cartItem));

        when(cartItem.getQuantity()).thenReturn(0);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrderFromCart_shouldThrowExceptionWhenPlantDoesNotExist() {

        when(cart.getId()).thenReturn(1L);
        when(cartItem.getPlantId()).thenReturn(10L);
        when(cartItem.getQuantity()).thenReturn(2);

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(profile);

        when(cartRepository.findByCustomerEmail("customer@test.com"))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(cartItem));

        when(orderClientService.getProductById("Bearer test-token", 10L))
                .thenReturn(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }
    @Test
    void createOrderFromCart_shouldThrowExceptionWhenStockIsInsufficient() {

        when(cart.getId()).thenReturn(1L);
        when(cartItem.getPlantId()).thenReturn(10L);
        when(cartItem.getQuantity()).thenReturn(2);

        plant.setStock(1);

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(profile);

        when(cartRepository.findByCustomerEmail("customer@test.com"))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findByCartId(1L))
                .thenReturn(List.of(cartItem));

        when(orderClientService.getProductById("Bearer test-token", 10L))
                .thenReturn(plant);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }
    @Test
    void createOrderFromCart_shouldThrowExceptionWhenDeliveryAddressIsEmpty() {

        UserProfileResponse emptyProfile = new UserProfileResponse();

        when(orderClientService.getMyProfile("Bearer test-token"))
                .thenReturn(emptyProfile);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrderFromCart(jwt)
        );

        verify(orderClientService).getMyProfile("Bearer test-token");
        verifyNoInteractions(cartRepository);
        verifyNoInteractions(orderSagaPersistenceService);
    }
}
