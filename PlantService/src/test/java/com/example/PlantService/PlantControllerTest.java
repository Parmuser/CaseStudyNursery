package com.example.PlantService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.PlantService.Controller.PlantController;
import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;
import com.example.PlantService.Dto.ReservationRequest;
import com.example.PlantService.Service.PlantService;

@ExtendWith(MockitoExtension.class)
class PlantControllerTest {

    @Mock
    private PlantService service;

    @InjectMocks
    private PlantController controller;

    @Mock
    private PlantRequest plantRequest;

    @Mock
    private PlantResponse plantResponse;

    @Mock
    private ReservationRequest reservationRequest;

    private final String internalSecret = "test-internal-secret";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                controller,
                "internalServiceSecret",
                internalSecret
        );
    }

    @Test
    void createPlant_success() {
        when(service.createPlant(plantRequest)).thenReturn(plantResponse);
        when(plantResponse.getId()).thenReturn(1L);

        ResponseEntity<PlantResponse> response =
                controller.createPlant(plantRequest);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(plantResponse, response.getBody());

        verify(service).createPlant(plantRequest);
    }


    @Test
    void getPlantById_success() {
        when(service.getPlantById(1L)).thenReturn(plantResponse);

        ResponseEntity<PlantResponse> response =
                controller.getPlantById(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(plantResponse, response.getBody());

        verify(service).getPlantById(1L);
    }


    @Test
    void getAllPlants_success() {
        List<PlantResponse> plants = List.of(plantResponse);

        when(service.getAllPlants()).thenReturn(plants);

        ResponseEntity<List<PlantResponse>> response =
                controller.getAllPlants();

        assertEquals(200, response.getStatusCode().value());
        assertEquals(plants, response.getBody());

        verify(service).getAllPlants();
    }

    @Test
    void getAllPlants_emptyList() {
        when(service.getAllPlants()).thenReturn(List.of());

        ResponseEntity<List<PlantResponse>> response =
                controller.getAllPlants();

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isEmpty());

        verify(service).getAllPlants();
    }
    
    @Test
    void updatePlant_success() {
        when(service.updatePlant(1L, plantRequest))
                .thenReturn(plantResponse);

        ResponseEntity<PlantResponse> response =
                controller.updatePlant(1L, plantRequest);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(plantResponse, response.getBody());

        verify(service).updatePlant(1L, plantRequest);
    }

    @Test
    void deletePlant_success() {
        doNothing().when(service).deletePlant(1L);

        ResponseEntity<String> response =
                controller.deletePlant(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("Plant deleted successfully", response.getBody());

        verify(service).deletePlant(1L);
    }


@Test
void testRole_success() {
    Authentication authentication = mock(Authentication.class);

    doReturn(List.of(new SimpleGrantedAuthority("ROLE_Admin")))
            .when(authentication).getAuthorities();

    String response = controller.testRole(authentication);

    assertTrue(response.contains("ROLE_Admin"));

    verify(authentication).getAuthorities();
}


    @Test
    void getTotalPlants_success() {
        when(service.getTotalPlants()).thenReturn(10L);

        ResponseEntity<Long> response =
                controller.getTotalPlants();

        assertEquals(200, response.getStatusCode().value());
        assertEquals(10L, response.getBody());

        verify(service).getTotalPlants();
    }

    @Test
    void reserveStock_success() {
        when(reservationRequest.getOrderId()).thenReturn(100L);
        when(reservationRequest.getPlantId()).thenReturn(1L);
        when(reservationRequest.getQuantity()).thenReturn(5);

        ResponseEntity<Void> response = controller.reserveStock(
                internalSecret,
                reservationRequest
        );

        assertEquals(204, response.getStatusCode().value());

        verify(service).reserveStock(100L, 1L, 5);
    }

    @Test
    void reserveStock_invalidSecret() {
        assertThrows(
                ResponseStatusException.class,
                () -> controller.reserveStock(
                        "wrong-secret",
                        reservationRequest
                )
        );

        verifyNoInteractions(service);
    }

    @Test
    void confirmReservation_success() {
        when(reservationRequest.getOrderId()).thenReturn(100L);
        when(reservationRequest.getPlantId()).thenReturn(1L);

        ResponseEntity<Void> response =
                controller.confirmReservation(
                        internalSecret,
                        reservationRequest
                );

        assertEquals(204, response.getStatusCode().value());

        verify(service).confirmReservation(100L, 1L);
    }

    @Test
    void confirmReservation_invalidSecret() {
        assertThrows(
                ResponseStatusException.class,
                () -> controller.confirmReservation(
                        "wrong-secret",
                        reservationRequest
                )
        );

        verifyNoInteractions(service);
    }

    @Test
    void releaseReservation_success() {
        when(reservationRequest.getOrderId()).thenReturn(100L);
        when(reservationRequest.getPlantId()).thenReturn(1L);

        ResponseEntity<Void> response =
                controller.releaseReservation(
                        internalSecret,
                        reservationRequest
                );

        assertEquals(204, response.getStatusCode().value());

        verify(service).releaseReservation(100L, 1L);
    }

    @Test
    void releaseReservation_invalidSecret() {
        assertThrows(
                ResponseStatusException.class,
                () -> controller.releaseReservation(
                        "wrong-secret",
                        reservationRequest
                )
        );

        verifyNoInteractions(service);
    }

    @Test
    void reserveStock_nullSecret() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.reserveStock(
                        null,
                        reservationRequest
                )
        );

        assertEquals(FORBIDDEN, exception.getStatusCode());

        verifyNoInteractions(service);
    }
}

