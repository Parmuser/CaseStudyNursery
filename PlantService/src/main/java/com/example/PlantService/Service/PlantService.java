package com.example.PlantService.Service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;

public interface PlantService {

    PlantResponse createPlant(PlantRequest request);

    PlantResponse getPlantById(Long id);

    List<PlantResponse> getAllPlants();

    PlantResponse updatePlant(Long id,PlantRequest request);

    void deletePlant(Long id);
    
    long getTotalPlants();
    
    void reserveStock(Long orderId, Long plantId, Integer quantity);

    void confirmReservation(Long orderId, Long plantId);

    void releaseReservation(Long orderId, Long plantId);
    
    void restoreConfirmedReservation(
    	    Long orderId,
    	    Long plantId
    	);
    Page<PlantResponse> searchPlants(
            String keyword,
            String category,
            Double minPrice,
            Double maxPrice,
            Pageable pageable
    );
}
