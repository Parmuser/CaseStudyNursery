package com.example.order_tracking;
import com.example.order_tracking.Config.InternalServiceConfig;
import com.example.order_tracking.Controller.TrackingController;
import com.example.order_tracking.CustomException.GlobalExceptionHandler;
import com.example.order_tracking.CustomException.TrackingServiceException;
import com.example.order_tracking.Dto.AgentTrackingUpdateRequest;
import com.example.order_tracking.Dto.CreateTrackingRequest;
import com.example.order_tracking.Dto.TrackingResponse;
import com.example.order_tracking.Dto.UpdateTrackingRequest;
import com.example.order_tracking.Entity.TrackingStatus;
import com.example.order_tracking.Service.TrackingService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TrackingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TrackingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TrackingService trackingService;

    @MockitoBean
    private InternalServiceConfig internalServiceConfig;

    private TrackingResponse createResponse() {
        return TrackingResponse.builder()
                .trackingId(1L)
                .orderId(100L)
                .currentStatus(TrackingStatus.ORDER_PLACED)
                .deliveryAddress("Bangalore")
                .estimatedDelivery(LocalDateTime.now().plusDays(1))
                .currentLocation("Warehouse")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .history(Collections.emptyList())
                .build();
    }

    @Test
    void createTracking_shouldReturn201() throws Exception {

        when(trackingService.createTracking(any(CreateTrackingRequest.class)))
                .thenReturn(createResponse());

        mockMvc.perform(post("/tracking/internal/orders")
                        .header("X-Internal-Service-Key", "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "orderId": 100,
                                    "deliveryAddress": "Bangalore"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(100))
                .andExpect(jsonPath("$.currentStatus").value("ORDER_PLACED"))
                .andExpect(jsonPath("$.deliveryAddress").value("Bangalore"));

        verify(internalServiceConfig).validate("test-secret");
        verify(trackingService).createTracking(any(CreateTrackingRequest.class));
    }

    @Test
    void createTracking_shouldReturn400WhenOrderIdIsMissing() throws Exception {

        mockMvc.perform(post("/tracking/internal/orders")
                        .header("X-Internal-Service-Key", "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "deliveryAddress": "Bangalore"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(trackingService);
    }

    @Test
    void createTracking_shouldReturn403WhenInternalKeyIsInvalid() throws Exception {

        doThrow(new TrackingServiceException(
                "Invalid internal service key",
                HttpStatus.FORBIDDEN
        )).when(internalServiceConfig).validate("wrong-secret");

        mockMvc.perform(post("/tracking/internal/orders")
                        .header("X-Internal-Service-Key", "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "orderId": 100,
                                    "deliveryAddress": "Bangalore"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message")
                        .value("Invalid internal service key"));

        verifyNoInteractions(trackingService);
    }

    @Test
    void updateTracking_shouldReturn200() throws Exception {

        when(trackingService.updateTracking(
                eq(100L),
                any(UpdateTrackingRequest.class)
        )).thenReturn(createResponse());

        mockMvc.perform(put("/tracking/internal/orders/100")
                        .header("X-Internal-Service-Key", "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": "PROCESSING",
                                    "description": "Order is being processed",
                                    "location": "Warehouse"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100));

        verify(internalServiceConfig).validate("test-secret");
        verify(trackingService).updateTracking(
                eq(100L),
                any(UpdateTrackingRequest.class)
        );
    }

    @Test
    void updateTracking_shouldReturn400WhenStatusIsMissing() throws Exception {

        mockMvc.perform(put("/tracking/internal/orders/100")
                        .header("X-Internal-Service-Key", "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "description": "Order is being processed"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(trackingService);
    }

    @Test
    void updateTrackingByAdmin_shouldReturn200() throws Exception {

        when(trackingService.updateTracking(
                eq(100L),
                any(UpdateTrackingRequest.class)
        )).thenReturn(createResponse());

        mockMvc.perform(put("/tracking/admin/orders/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": "PROCESSING",
                                    "description": "Admin updated tracking",
                                    "location": "Bangalore"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100));

        verify(trackingService).updateTracking(
                eq(100L),
                any(UpdateTrackingRequest.class)
        );
    }

    @Test
    void getTracking_shouldReturn200() throws Exception {

        when(trackingService.getTrackingByOrderId(100L))
                .thenReturn(createResponse());

        mockMvc.perform(get("/tracking/orders/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100))
                .andExpect(jsonPath("$.currentStatus").value("ORDER_PLACED"))
                .andExpect(jsonPath("$.deliveryAddress").value("Bangalore"));

        verify(trackingService).getTrackingByOrderId(100L);
    }

    @Test
    void getTracking_shouldReturn404WhenOrderDoesNotExist() throws Exception {

        when(trackingService.getTrackingByOrderId(100L))
                .thenThrow(new TrackingServiceException(
                        "Tracking not found",
                        HttpStatus.NOT_FOUND
                ));

        mockMvc.perform(get("/tracking/orders/100"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Tracking not found"));
    }

    @Test
    void updateTrackingByAgent_shouldReturn200() throws Exception {

        when(trackingService.updateTrackingByAgent(
                eq(100L),
                any(AgentTrackingUpdateRequest.class),
                isNull()
        )).thenReturn(createResponse());

        mockMvc.perform(put("/tracking/agent/orders/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": "OUT_FOR_DELIVERY"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100));

        verify(trackingService).updateTrackingByAgent(
                eq(100L),
                any(AgentTrackingUpdateRequest.class),
                isNull()
        );
    }

    @Test
    void updateTrackingByAgent_shouldReturn400WhenStatusIsMissing()
            throws Exception {

        mockMvc.perform(put("/tracking/agent/orders/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(trackingService);
    }

    @Test
    void genericException_shouldReturn500() throws Exception {

        when(trackingService.getTrackingByOrderId(100L))
                .thenThrow(new RuntimeException("Database unavailable"));

        mockMvc.perform(get("/tracking/orders/100"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred"));
    }
}

