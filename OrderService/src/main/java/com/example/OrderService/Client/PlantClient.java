
package com.example.OrderService.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import com.example.OrderService.Dto.PlantResponse;
import com.example.OrderService.Dto.ReservationRequest;

@FeignClient(
        name = "PLANT-SERVICE",
        url = "${plant.service.url}"
)
public interface PlantClient {

    @GetMapping("/plants/{id}")
    PlantResponse getProductById(
            @RequestHeader("Authorization") String token,
            @PathVariable("id") Long id
    );

    @PostMapping("/plants/internal/reservations")
    void reserveStock(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request
    );

    @PutMapping("/plants/internal/reservations/confirm")
    void confirmReservation(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request
    );

    @PutMapping("/plants/internal/reservations/release")
    void releaseReservation(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request
    );
    
    @PutMapping("/plants/internal/reservations/restore-confirmed")
    void restoreConfirmedReservation(
        @RequestHeader("X-Internal-Service-Key") String secret,
        @RequestBody ReservationRequest request
    );
}
