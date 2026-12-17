package com.example.OrderService;


import com.example.OrderService.Client.AuthClient;
import com.example.OrderService.Client.PaymentClient;
import com.example.OrderService.Client.PlantClient;
import com.example.OrderService.Client.TrackingClient;
import com.example.OrderService.Dto.CreateTrackingRequest;
import com.example.OrderService.Dto.PaymentStatusResponse;
import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.ReservationRequest;
import com.example.OrderService.Dto.UpdateTrackingRequest;
import com.example.OrderService.Dto.UserProfileResponse;
import com.example.OrderService.ServiceImpl.OrderClientService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderClientServiceTest {

    @Mock
    private AuthClient authClient;

    @Mock
    private PaymentClient paymentClient;

    @Mock
    private PlantClient plantClient;

    @Mock
    private TrackingClient trackingClient;

    @InjectMocks
    private OrderClientService orderClientService;

    @Test
    void getMyProfile_ShouldDelegateToAuthClient() {

        String token = "Bearer test-token";
        UserProfileResponse expected = new UserProfileResponse();

        when(authClient.getMyProfile(token)).thenReturn(expected);

        UserProfileResponse actual = orderClientService.getMyProfile(token);

        assertSame(expected, actual);
        verify(authClient).getMyProfile(token);
    }

    @Test
    void getPaymentStatus_ShouldDelegateToPaymentClient() {

        Long orderId = 101L;
        String secret = "internal-secret";
        PaymentStatusResponse expected = new PaymentStatusResponse();

        when(paymentClient.getPaymentStatus(orderId, secret))
                .thenReturn(expected);

        PaymentStatusResponse actual =
                orderClientService.getPaymentStatus(orderId, secret);

        assertSame(expected, actual);
        verify(paymentClient).getPaymentStatus(orderId, secret);
    }

    @Test
    void getProductById_ShouldDelegateToPlantClient() {

        String token = "Bearer test-token";
        Long plantId = 10L;
        PlantResponse expected = new PlantResponse();

        when(plantClient.getProductById(token, plantId))
                .thenReturn(expected);

        PlantResponse actual =
                orderClientService.getProductById(token, plantId);

        assertSame(expected, actual);
        verify(plantClient).getProductById(token, plantId);
    }

    @Test
    void reserveStock_ShouldDelegateToPlantClient() {

        String token = "Bearer test-token";
        ReservationRequest request = new ReservationRequest();

        orderClientService.reserveStock(token, request);

        verify(plantClient).reserveStock(token, request);
    }

    @Test
    void confirmReservation_ShouldDelegateToPlantClient() {

        String token = "Bearer test-token";
        ReservationRequest request = new ReservationRequest();

        orderClientService.confirmReservation(token, request);

        verify(plantClient).confirmReservation(token, request);
    }

    @Test
    void releaseReservation_ShouldDelegateToPlantClient() {

        String token = "Bearer test-token";
        ReservationRequest request = new ReservationRequest();

        orderClientService.releaseReservation(token, request);

        verify(plantClient).releaseReservation(token, request);
    }

    @Test
    void createTracking_ShouldDelegateToTrackingClient() {

        String token = "Bearer test-token";
        CreateTrackingRequest request = new CreateTrackingRequest();

        orderClientService.createTracking(token, request);

        verify(trackingClient).createTracking(token, request);
    }

    @Test
    void updateTracking_ShouldDelegateToTrackingClient() {

        String token = "Bearer test-token";
        Long trackingId = 501L;
        UpdateTrackingRequest request = new UpdateTrackingRequest();

        orderClientService.updateTracking(token, trackingId, request);

        verify(trackingClient).updateTracking(token, trackingId, request);
    }
}

