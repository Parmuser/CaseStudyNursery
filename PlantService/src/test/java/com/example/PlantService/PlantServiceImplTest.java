package com.example.PlantService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.PlantService.CustomException.ResourceNotFoundException;
import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;
import com.example.PlantService.Entity.Plant;
import com.example.PlantService.Entity.PlantReservation;
import com.example.PlantService.Entity.ReservationStatus;
import com.example.PlantService.Mapper.PlantMapper;
import com.example.PlantService.Repository.PlantRepository;
import com.example.PlantService.Repository.PlantReservationRepository;
import com.example.PlantService.Serviceimpl.PlantServiceImpl;

@ExtendWith(MockitoExtension.class)
class PlantServiceImplTest {

    @Mock
    private PlantRepository repo;

    @Mock
    private PlantMapper mapper;

    @Mock
    private PlantReservationRepository reservationRepo;

    @InjectMocks
    private PlantServiceImpl service;

    private Plant plant;
    private PlantRequest request;
    private PlantResponse response;

    @BeforeEach
    void setUp() {
        plant = mock(Plant.class);
        request = mock(PlantRequest.class);
        response = mock(PlantResponse.class);
    }

    @Test
    void createPlant_success() {

        when(mapper.toEntity(request)).thenReturn(plant);
        when(repo.save(plant)).thenReturn(plant);
        when(mapper.toResponse(plant)).thenReturn(response);

        PlantResponse result = service.createPlant(request);

        assertNotNull(result);
        assertEquals(response, result);

        verify(mapper).toEntity(request);
        verify(repo).save(plant);
        verify(mapper).toResponse(plant);
    }

    @Test
    void getPlantById_success() {

        when(repo.findById(1L)).thenReturn(Optional.of(plant));
        when(mapper.toResponse(plant)).thenReturn(response);

        PlantResponse result = service.getPlantById(1L);

        assertNotNull(result);
        assertEquals(response, result);

        verify(repo).findById(1L);
    }

    @Test
    void getPlantById_notFound() {

        when(repo.findById(1L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.getPlantById(1L)
        );

        verify(mapper, never()).toResponse(any());
    }
    
    @Test
    void getAllPlants_success() {

        when(repo.findAll()).thenReturn(List.of(plant));
        when(mapper.toResponse(plant)).thenReturn(response);

        List<PlantResponse> result = service.getAllPlants();

        assertEquals(1, result.size());
        assertEquals(response, result.get(0));
    }

    @Test
    void getAllPlants_emptyList() {

        when(repo.findAll()).thenReturn(List.of());

        List<PlantResponse> result = service.getAllPlants();

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void updatePlant_success() {

        when(repo.findById(1L)).thenReturn(Optional.of(plant));
        when(repo.save(plant)).thenReturn(plant);
        when(mapper.toResponse(plant)).thenReturn(response);

        PlantResponse result = service.updatePlant(1L, request);

        assertEquals(response, result);

        verify(mapper).updatePlantFromRequest(request, plant);
        verify(repo).save(plant);
    }

    @Test
    void updatePlant_notFound() {

        when(repo.findById(1L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.updatePlant(1L, request)
        );

        verify(repo, never()).save(any());
    }

    @Test
    void deletePlant_success() {

        when(repo.findById(1L)).thenReturn(Optional.of(plant));

        assertDoesNotThrow(() -> service.deletePlant(1L));

        verify(repo).delete(plant);
    }

    @Test
    void deletePlant_notFound() {

        when(repo.findById(1L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.deletePlant(1L)
        );

        verify(repo, never()).delete(any(Plant.class));
    }

    @Test
    void getTotalPlants_success() {

        when(repo.count()).thenReturn(10L);

        long result = service.getTotalPlants();

        assertEquals(10L, result);
    }

    @Test
    void reserveStock_success() {

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.empty());

        when(plant.getStock()).thenReturn(20);

        when(repo.save(plant)).thenReturn(plant);

        service.reserveStock(100L, 1L, 5);

        verify(plant).setStock(15);
        verify(repo).save(plant);
        verify(reservationRepo).save(any(PlantReservation.class));
    }

    @Test
    void reserveStock_invalidQuantity() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.reserveStock(100L, 1L, 0)
        );

        verify(repo, never()).findByIdForUpdate(any());
    }

    @Test
    void reserveStock_nullQuantity() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.reserveStock(100L, 1L, null)
        );

        verify(repo, never()).findByIdForUpdate(any());
    }

    @Test
    void reserveStock_plantNotFound() {

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> service.reserveStock(100L, 1L, 5)
        );

        verify(reservationRepo, never()).save(any());
    }

    @Test
    void reserveStock_insufficientStock() {

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.empty());

        when(plant.getStock()).thenReturn(3);

        assertThrows(
                IllegalStateException.class,
                () -> service.reserveStock(100L, 1L, 5)
        );

        verify(repo, never()).save(any());
        verify(reservationRepo, never()).save(any());
    }

    @Test
    void reserveStock_existingReservedReservation() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RESERVED);

        assertDoesNotThrow(
                () -> service.reserveStock(100L, 1L, 5)
        );

        verify(repo, never()).save(any());
        verify(reservationRepo, never()).save(any());
    }

    @Test
    void reserveStock_existingConfirmedReservation() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.CONFIRMED);

        assertDoesNotThrow(
                () -> service.reserveStock(100L, 1L, 5)
        );

        verify(repo, never()).save(any());
    }

    @Test
    void reserveStock_existingReleasedReservation() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RELEASED);

        assertThrows(
                IllegalStateException.class,
                () -> service.reserveStock(100L, 1L, 5)
        );
    }

    @Test
    void confirmReservation_success() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RESERVED);

        service.confirmReservation(100L, 1L);

        verify(reservation).setStatus(ReservationStatus.CONFIRMED);
        verify(reservationRepo).save(reservation);
    }

    @Test
    void confirmReservation_notFound() {

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> service.confirmReservation(100L, 1L)
        );
    }

    @Test
    void confirmReservation_alreadyConfirmed() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.CONFIRMED);

        assertDoesNotThrow(
                () -> service.confirmReservation(100L, 1L)
        );

        verify(reservationRepo, never()).save(any());
    }

    @Test
    void confirmReservation_invalidStatus() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RELEASED);

        assertThrows(
                IllegalStateException.class,
                () -> service.confirmReservation(100L, 1L)
        );

        verify(reservationRepo, never()).save(any());
    }

    @Test
    void releaseReservation_success() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RESERVED);

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(plant));

        when(plant.getStock()).thenReturn(10);
        when(reservation.getQuantity()).thenReturn(5);

        service.releaseReservation(100L, 1L);

        verify(plant).setStock(15);
        verify(repo).save(plant);

        verify(reservation)
                .setStatus(ReservationStatus.RELEASED);

        verify(reservationRepo).save(reservation);
    }

    @Test
    void releaseReservation_notFound() {

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> service.releaseReservation(100L, 1L)
        );
    }

    @Test
    void releaseReservation_alreadyReleased() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RELEASED);

        assertDoesNotThrow(
                () -> service.releaseReservation(100L, 1L)
        );

        verify(repo, never()).findByIdForUpdate(any());
    }

    @Test
    void releaseReservation_confirmedReservation() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.CONFIRMED);

        assertThrows(
                IllegalStateException.class,
                () -> service.releaseReservation(100L, 1L)
        );

        verify(repo, never()).findByIdForUpdate(any());
    }

    @Test
    void releaseReservation_plantNotFound() {

        PlantReservation reservation = mock(PlantReservation.class);

        when(reservationRepo.findByOrderIdAndPlantId(100L, 1L))
                .thenReturn(Optional.of(reservation));

        when(reservation.getStatus())
                .thenReturn(ReservationStatus.RESERVED);

        when(repo.findByIdForUpdate(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> service.releaseReservation(100L, 1L)
        );

        verify(reservationRepo, never()).save(any());
    }
}

