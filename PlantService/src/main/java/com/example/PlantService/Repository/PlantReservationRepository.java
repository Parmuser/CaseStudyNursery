package com.example.PlantService.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.PlantService.Entity.PlantReservation;

import jakarta.persistence.LockModeType;

public interface PlantReservationRepository
        extends JpaRepository<PlantReservation, Long> {

    Optional<PlantReservation> findByOrderIdAndPlantId(
            Long orderId,
            Long plantId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
        FROM PlantReservation r
        WHERE r.orderId = :orderId
          AND r.plantId = :plantId
        """)
    Optional<PlantReservation> findByOrderIdAndPlantIdForUpdate(
            @Param("orderId") Long orderId,
            @Param("plantId") Long plantId
    );
}