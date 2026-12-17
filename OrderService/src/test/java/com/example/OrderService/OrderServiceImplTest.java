package com.example.OrderService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.OrderService.CustomException.OrderServiceException;
import com.example.OrderService.Dto.OrderRequest;
import com.example.OrderService.Dto.OrderResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.Entity.Order;
import com.example.OrderService.Entity.OrderStatus;
import com.example.OrderService.Entity.SagaStatus;
import com.example.OrderService.Mapper.OrderMapper;
import com.example.OrderService.Repository.CartItemRepository;
import com.example.OrderService.Repository.CartRepository;
import com.example.OrderService.Repository.OrderRepository;
import com.example.OrderService.ServiceImpl.OrderClientService;
import com.example.OrderService.ServiceImpl.OrderSagaPersistenceService;
import com.example.OrderService.ServiceImpl.OrderServiceImpl;
import com.example.OrderService.ServiceImpl.SagaTrackingService;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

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
    private OrderRequest request;
    private UserProfileResponse profile;
    private PlantResponse plant;

    private static final String CUSTOMER_EMAIL = "customer@test.com";
    private static final String TOKEN = "Bearer test-token";
    private static final String SECRET = "test-secret";

    @BeforeEach
    void setUp() {

        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(CUSTOMER_EMAIL)
                .build();

        request = new OrderRequest();
        request.setPlantId(10L);
        request.setQuantity(2);

        profile = new UserProfileResponse();
        profile.setAddressLine1("10 Main Road");
        profile.setAddressLine2("Near Park");
        profile.setCity("Bangalore");
        profile.setState("Karnataka");
        profile.setPinCode("560001");
        profile.setCountry("India");

        plant = new PlantResponse();
        plant.setId(10L);
        plant.setPrice(100.0);
        plant.setStock(20);

        ReflectionTestUtils.setField(
                orderService,
                "internalServiceSecret",
                SECRET
        );
    }

    @Test
    void createOrder_shouldThrowException_whenRequestIsNull() {

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(null, jwt)
        );

        verifyNoInteractions(orderClientService);
        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenJwtIsNull() {

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, null)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenPlantIdIsNull() {

        request.setPlantId(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenQuantityIsNull() {

        request.setQuantity(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenQuantityIsZero() {

        request.setQuantity(0);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenQuantityIsNegative() {

        request.setQuantity(-1);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenCustomerEmailIsMissing() {

        Jwt invalidJwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(" ")
                .build();

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, invalidJwt)
        );

        verifyNoInteractions(orderClientService);
    }

    @Test
    void createOrder_shouldThrowException_whenProfileIsNull() {

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verify(orderClientService).getMyProfile(TOKEN);
        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenDeliveryAddressIsMissing() {

        UserProfileResponse emptyProfile = new UserProfileResponse();

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(emptyProfile);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenPlantIsNotFound() {

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(null);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenPlantPriceIsNull() {

        plant.setPrice(null);

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenPlantPriceIsNegative() {

        plant.setPrice(-10.0);

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenPlantStockIsNull() {

        plant.setStock(null);

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldThrowException_whenRequestedQuantityExceedsStock() {

        plant.setStock(1);

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        assertThrows(
                OrderServiceException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verifyNoInteractions(orderSagaPersistenceService);
    }

    @Test
    void createOrder_shouldCreateOrderSuccessfully() {

        Order order = new Order();

        Order savedOrder = Order.builder()
                .id(100L)
                .plantId(10L)
                .quantity(2)
                .customerEmail(CUSTOMER_EMAIL)
                .deliveryAddress(
                        "10 Main Road, Near Park, Bangalore, Karnataka, 560001, India"
                )
                .status(OrderStatus.PENDING_PAYMENT)
                .totalAmount(200.0)
                .build();

        OrderResponse expectedResponse = new OrderResponse();
        expectedResponse.setId(100L);

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        when(mapper.toEntity(request))
                .thenReturn(order);

        when(orderSagaPersistenceService.saveOrderAndCreateSaga(any(Order.class)))
                .thenReturn(savedOrder);

        when(mapper.toResponse(savedOrder))
                .thenReturn(expectedResponse);

        OrderResponse result = orderService.createOrder(request, jwt);

        assertNotNull(result);
        assertEquals(100L, result.getId());

        assertEquals(CUSTOMER_EMAIL, order.getCustomerEmail());
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        assertEquals(200.0, order.getTotalAmount());

        verify(orderClientService).reserveStock(
                eq(SECRET),
                argThat(reservation ->
                        reservation.getOrderId().equals(100L)
                        && reservation.getPlantId().equals(10L)
                        && reservation.getQuantity().equals(2)
                )
        );

        verify(sagaTrackingService).updateStatus(
                100L,
                SagaStatus.STOCK_RESERVED
        );

        verify(sagaTrackingService).updateStatus(
                100L,
                SagaStatus.PAYMENT_PENDING
        );

        verify(mapper).toResponse(savedOrder);
    }

    @Test
    void createOrder_shouldRecordFailure_whenStockReservationFails() {

        Order order = new Order();

        Order savedOrder = Order.builder()
                .id(100L)
                .plantId(10L)
                .quantity(2)
                .customerEmail(CUSTOMER_EMAIL)
                .status(OrderStatus.PENDING_PAYMENT)
                .totalAmount(200.0)
                .build();

        when(orderClientService.getMyProfile(TOKEN))
                .thenReturn(profile);

        when(orderClientService.getProductById(TOKEN, 10L))
                .thenReturn(plant);

        when(mapper.toEntity(request))
                .thenReturn(order);

        when(orderSagaPersistenceService.saveOrderAndCreateSaga(any(Order.class)))
                .thenReturn(savedOrder);

        doThrow(new RuntimeException("Stock reservation failed"))
                .when(orderClientService)
                .reserveStock(eq(SECRET), any());

        assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(request, jwt)
        );

        verify(sagaTrackingService).recordFailure(
                100L,
                "Stock reservation failed"
        );

        verify(sagaTrackingService, never()).updateStatus(
                100L,
                SagaStatus.STOCK_RESERVED
        );

        verify(orderClientService, never()).releaseReservation(
                anyString(),
                any()
        );
    }

    @Test
    void getOrderById_shouldThrowException_whenIdIsNull() {

        assertThrows(
                OrderServiceException.class,
                () -> orderService.getOrderById(null)
        );

        verifyNoInteractions(mapper);
    }

    @Test
    void getOrderById_shouldThrowException_whenOrderDoesNotExist() {

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderServiceException.class,
                () -> orderService.getOrderById(100L)
        );

        verify(mapper, never()).toResponse(any());
    }

    @Test
    void getOrderById_shouldReturnOrderResponse() {

        Order order = Order.builder()
                .id(100L)
                .customerEmail(CUSTOMER_EMAIL)
                .status(OrderStatus.PENDING_PAYMENT)
                .build();

        OrderResponse expectedResponse = new OrderResponse();
        expectedResponse.setId(100L);

        when(repo.findWithItemsById(100L))
                .thenReturn(Optional.of(order));

        when(mapper.toResponse(order))
                .thenReturn(expectedResponse);

        OrderResponse result = orderService.getOrderById(100L);

        assertNotNull(result);
        assertEquals(100L, result.getId());

        verify(repo).findWithItemsById(100L);
        verify(mapper).toResponse(order);
    }

    @Test
    void getAllOrders_shouldReturnMappedOrders() {

        List<Order> orders = List.of(new Order());

        List<OrderResponse> expectedResponses =
                List.of(new OrderResponse());

        when(repo.findAll()).thenReturn(orders);

        when(mapper.toResponseList(orders))
                .thenReturn(expectedResponses);

        List<OrderResponse> result = orderService.getAllOrders();

        assertEquals(1, result.size());

        verify(repo).findAll();
        verify(mapper).toResponseList(orders);
    }

    @Test
    void getOrdersByCustomer_shouldThrowException_whenEmailIsNull() {

        assertThrows(
                OrderServiceException.class,
                () -> orderService.getOrdersByCustomer(null)
        );

        verify(repo, never()).findByCustomerEmail(anyString());
    }

    @Test
    void getOrdersByCustomer_shouldThrowException_whenEmailIsBlank() {

        assertThrows(
                OrderServiceException.class,
                () -> orderService.getOrdersByCustomer(" ")
        );

        verify(repo, never()).findByCustomerEmail(anyString());
    }

    @Test
    void getOrdersByCustomer_shouldReturnCustomerOrders() {

        List<Order> orders = List.of(new Order());

        List<OrderResponse> expectedResponses =
                List.of(new OrderResponse());

        when(repo.findByCustomerEmail(CUSTOMER_EMAIL))
                .thenReturn(orders);

        when(mapper.toResponseList(orders))
                .thenReturn(expectedResponses);

        List<OrderResponse> result =
                orderService.getOrdersByCustomer(CUSTOMER_EMAIL);

        assertEquals(1, result.size());

        verify(repo).findByCustomerEmail(CUSTOMER_EMAIL);
        verify(mapper).toResponseList(orders);
    }

    @Test
    void getTotalOrders_shouldReturnRepositoryCount() {

        when(repo.count()).thenReturn(25L);

        long result = orderService.getTotalOrders();

        assertEquals(25L, result);
        verify(repo).count();
    }

    @Test
    void getPendingOrders_shouldReturnPendingOrderCount() {

        when(repo.countByStatus(OrderStatus.PENDING_PAYMENT))
                .thenReturn(5L);

        long result = orderService.getPendingOrders();

        assertEquals(5L, result);

        verify(repo).countByStatus(OrderStatus.PENDING_PAYMENT);
    }
}

