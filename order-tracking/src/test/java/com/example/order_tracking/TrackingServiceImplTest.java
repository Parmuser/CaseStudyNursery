package com.example.order_tracking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Collections;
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

import com.example.order_tracking.Client.OrderServiceClient;
import com.example.order_tracking.CustomException.TrackingServiceException;
import com.example.order_tracking.Dto.AgentTrackingUpdateRequest;
import com.example.order_tracking.Dto.AssignedOrderResponse;
import com.example.order_tracking.Dto.CreateTrackingRequest;
import com.example.order_tracking.Dto.TrackingResponse;
import com.example.order_tracking.Dto.UpdateTrackingRequest;
import com.example.order_tracking.Entity.OrderTracking;
import com.example.order_tracking.Entity.TrackingEvent;
import com.example.order_tracking.Entity.TrackingStatus;
import com.example.order_tracking.Repository.OrderTrackingRepository;
import com.example.order_tracking.Repository.TrackingEventRepository;
import com.example.order_tracking.ServiceImpl.TrackingServiceImpl;

@ExtendWith(MockitoExtension.class)
class TrackingServiceImplTest {

    @Mock
    private OrderTrackingRepository trackingRepo;

    @Mock
    private TrackingEventRepository eventRepo;

    @Mock
    private OrderServiceClient orderServiceClient;

    @InjectMocks
    private TrackingServiceImpl trackingService;

    private OrderTracking tracking;

    @BeforeEach
    void setUp() {
        tracking = OrderTracking.builder()
                .id(1L)
                .orderId(100L)
                .currentStatus(TrackingStatus.SHIPPED)
                .deliveryAddress("Bangalore")
                .currentLocation("Warehouse")
                .estimatedDelivery(LocalDateTime.now().plusDays(1))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }


    @Test
    void createTracking_shouldCreateNewTrackingSuccessfully() {

        CreateTrackingRequest request = new CreateTrackingRequest();
        request.setOrderId(100L);
        request.setDeliveryAddress("Bangalore");

        when(trackingRepo.existsByOrderId(100L)).thenReturn(false);

        when(trackingRepo.save(any(OrderTracking.class)))
                .thenAnswer(invocation -> {
                    OrderTracking saved = invocation.getArgument(0);
                    saved.setId(1L);
                    return saved;
                });

        when(eventRepo.save(any(TrackingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.findByTrackingOrderByEventTimeAsc(any(OrderTracking.class)))
                .thenReturn(Collections.emptyList());

        TrackingResponse response = trackingService.createTracking(request);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertEquals(TrackingStatus.ORDER_PLACED, response.getCurrentStatus());
        assertEquals("Bangalore", response.getDeliveryAddress());

        verify(trackingRepo).save(any(OrderTracking.class));
        verify(eventRepo).save(any(TrackingEvent.class));
    }

    @Test
    void createTracking_shouldReturnExistingTrackingWhenOrderAlreadyExists() {

        CreateTrackingRequest request = new CreateTrackingRequest();
        request.setOrderId(100L);

        when(trackingRepo.existsByOrderId(100L)).thenReturn(true);
        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        when(eventRepo.findByTrackingOrderByEventTimeAsc(tracking))
                .thenReturn(Collections.emptyList());

        TrackingResponse response = trackingService.createTracking(request);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());

        verify(trackingRepo, never()).save(any(OrderTracking.class));
        verify(eventRepo, never()).save(any(TrackingEvent.class));
    }

    @Test
    void updateTracking_shouldUpdateTrackingSuccessfully() {

        UpdateTrackingRequest request = new UpdateTrackingRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);
        request.setDescription("Package is out for delivery");
        request.setLocation("Bangalore");
        request.setEstimatedDelivery(LocalDateTime.now().plusHours(5));

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        when(trackingRepo.save(any(OrderTracking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.save(any(TrackingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.findByTrackingOrderByEventTimeAsc(tracking))
                .thenReturn(Collections.emptyList());

        TrackingResponse response = trackingService.updateTracking(100L, request);

        assertNotNull(response);
        assertEquals(TrackingStatus.OUT_FOR_DELIVERY, response.getCurrentStatus());
        assertEquals("Bangalore", response.getCurrentLocation());

        verify(trackingRepo).save(tracking);
        verify(eventRepo).save(any(TrackingEvent.class));
    }

    @Test
    void updateTracking_shouldThrowNotFoundWhenTrackingDoesNotExist() {

        UpdateTrackingRequest request = new UpdateTrackingRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.empty());

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTracking(100L, request)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void updateTracking_shouldRejectUpdateWhenOrderIsDelivered() {

        tracking.setCurrentStatus(TrackingStatus.DELIVERED);

        UpdateTrackingRequest request = new UpdateTrackingRequest();
        request.setStatus(TrackingStatus.CANCELLED);

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTracking(100L, request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        verify(trackingRepo, never()).save(any(OrderTracking.class));
    }

    @Test
    void updateTracking_shouldRejectUpdateWhenOrderIsCancelled() {

        tracking.setCurrentStatus(TrackingStatus.CANCELLED);

        UpdateTrackingRequest request = new UpdateTrackingRequest();
        request.setStatus(TrackingStatus.PROCESSING);

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTracking(100L, request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    @Test
    void updateTracking_shouldRejectNullStatus() {

        UpdateTrackingRequest request = new UpdateTrackingRequest();
        request.setStatus(null);

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTracking(100L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void getTrackingByOrderId_shouldReturnTrackingSuccessfully() {

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        TrackingEvent event = TrackingEvent.builder()
                .id(10L)
                .tracking(tracking)
                .status(TrackingStatus.SHIPPED)
                .description("Package shipped")
                .location("Warehouse")
                .eventTime(LocalDateTime.now())
                .build();

        when(eventRepo.findByTrackingOrderByEventTimeAsc(tracking))
                .thenReturn(List.of(event));

        TrackingResponse response = trackingService.getTrackingByOrderId(100L);

        assertNotNull(response);
        assertEquals(100L, response.getOrderId());
        assertEquals(TrackingStatus.SHIPPED, response.getCurrentStatus());

        assertNotNull(response.getHistory());
        assertEquals(1, response.getHistory().size());
        assertEquals("Package shipped", response.getHistory().get(0).getDescription());
    }

    @Test
    void getTrackingByOrderId_shouldThrowNotFoundWhenTrackingDoesNotExist() {

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.empty());

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.getTrackingByOrderId(100L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void updateTrackingByAgent_shouldMoveShippedOrderToOutForDelivery() {

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        AssignedOrderResponse assignedOrder = new AssignedOrderResponse();
        assignedOrder.setId(100L);

        when(orderServiceClient.getMyAssignedOrders("Bearer test-token"))
                .thenReturn(List.of(assignedOrder));

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        when(trackingRepo.save(any(OrderTracking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.save(any(TrackingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.findByTrackingOrderByEventTimeAsc(tracking))
                .thenReturn(Collections.emptyList());

        TrackingResponse response =
                trackingService.updateTrackingByAgent(100L, request, jwt);

        assertNotNull(response);
        assertEquals(TrackingStatus.OUT_FOR_DELIVERY, response.getCurrentStatus());

        verify(orderServiceClient).getMyAssignedOrders("Bearer test-token");
        verify(trackingRepo).save(tracking);
        verify(eventRepo).save(any(TrackingEvent.class));
    }

    @Test
    void updateTrackingByAgent_shouldMoveOutForDeliveryOrderToDelivered() {

        tracking.setCurrentStatus(TrackingStatus.OUT_FOR_DELIVERY);

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.DELIVERED);

        AssignedOrderResponse assignedOrder = new AssignedOrderResponse();
        assignedOrder.setId(100L);

        when(orderServiceClient.getMyAssignedOrders("Bearer test-token"))
                .thenReturn(List.of(assignedOrder));

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        when(trackingRepo.save(any(OrderTracking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.save(any(TrackingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(eventRepo.findByTrackingOrderByEventTimeAsc(tracking))
                .thenReturn(Collections.emptyList());

        TrackingResponse response =
                trackingService.updateTrackingByAgent(100L, request, jwt);

        assertNotNull(response);
        assertEquals(TrackingStatus.DELIVERED, response.getCurrentStatus());
    }

    @Test
    void updateTrackingByAgent_shouldRejectNullJwt() {

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
    }

    @Test
    void updateTrackingByAgent_shouldRejectWrongRole() {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("role", "Customer")
                .build();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());

        verifyNoInteractions(orderServiceClient);
    }

    @Test
    void updateTrackingByAgent_shouldRejectOrderNotAssignedToAgent() {

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        AssignedOrderResponse anotherOrder = new AssignedOrderResponse();
        anotherOrder.setId(200L);

        when(orderServiceClient.getMyAssignedOrders("Bearer test-token"))
                .thenReturn(List.of(anotherOrder));

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());

        verify(trackingRepo, never()).save(any(OrderTracking.class));
    }

    @Test
    void updateTrackingByAgent_shouldRejectInvalidTargetStatus() {

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.PROCESSING);

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());

        verifyNoInteractions(orderServiceClient);
    }

    @Test
    void updateTrackingByAgent_shouldRejectNullStatus() {

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(null);

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void updateTrackingByAgent_shouldRejectInvalidStatusTransition() {

        // Current status is SHIPPED. Direct transition to DELIVERED is not allowed.
        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.DELIVERED);

        AssignedOrderResponse assignedOrder = new AssignedOrderResponse();
        assignedOrder.setId(100L);

        when(orderServiceClient.getMyAssignedOrders("Bearer test-token"))
                .thenReturn(List.of(assignedOrder));

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.of(tracking));

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        verify(trackingRepo, never()).save(any(OrderTracking.class));
    }

    @Test
    void updateTrackingByAgent_shouldThrowNotFoundWhenTrackingDoesNotExist() {

        Jwt jwt = createAgentJwt();

        AgentTrackingUpdateRequest request = new AgentTrackingUpdateRequest();
        request.setStatus(TrackingStatus.OUT_FOR_DELIVERY);

        AssignedOrderResponse assignedOrder = new AssignedOrderResponse();
        assignedOrder.setId(100L);

        when(orderServiceClient.getMyAssignedOrders("Bearer test-token"))
                .thenReturn(List.of(assignedOrder));

        when(trackingRepo.findByOrderId(100L)).thenReturn(Optional.empty());

        TrackingServiceException exception = assertThrows(
                TrackingServiceException.class,
                () -> trackingService.updateTrackingByAgent(100L, request, jwt)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    private Jwt createAgentJwt() {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("role", "Delivery_Agent")
                .build();
    }
}
