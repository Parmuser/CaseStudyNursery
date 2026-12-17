
package com.example.PlantService.Controller;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import java.util.List;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;
import com.example.PlantService.Dto.ReservationRequest;
import com.example.PlantService.Service.PlantService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/plants")
@RequiredArgsConstructor
@EnableMethodSecurity
public class PlantController {

    private static final Logger log =
            LoggerFactory.getLogger(PlantController.class);

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    private final PlantService service;

    @PreAuthorize("hasRole('Admin')")
    @PostMapping
    public ResponseEntity<PlantResponse> createPlant(
            @RequestBody PlantRequest request) {

        log.info("Received create plant request");

        PlantResponse response = service.createPlant(request);

        log.info("Plant creation request completed. PlantId={}",
                response.getId());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlantResponse> getPlantById(
            @PathVariable Long id) {

        log.info("Received get plant request. PlantId={}", id);

        PlantResponse response = service.getPlantById(id);

        log.info("Plant retrieved successfully. PlantId={}", id);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<PlantResponse>> getAllPlants() {

        log.info("Received get all plants request");

        List<PlantResponse> response = service.getAllPlants();

        log.info("Plants retrieved successfully. Count={}",
                response.size());

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Admin')")
    @PutMapping("/{id}")
    public ResponseEntity<PlantResponse> updatePlant(
            @PathVariable Long id,
            @RequestBody PlantRequest request) {

        log.info("Received update plant request. PlantId={}", id);

        PlantResponse response = service.updatePlant(id, request);

        log.info("Plant updated successfully. PlantId={}", id);

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('Admin')")
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deletePlant(
            @PathVariable Long id) {

        log.info("Received delete plant request. PlantId={}", id);

        service.deletePlant(id);

        log.info("Plant deleted successfully. PlantId={}", id);

        return ResponseEntity.ok("Plant deleted successfully");
    }

    @GetMapping("/test-role")
    public String testRole(Authentication authentication) {

        log.info("Received test-role request");

        String authorities = authentication.getAuthorities().toString();

        log.info("User authorities retrieved successfully");

        return authorities;
    }

    @PreAuthorize("hasRole('Admin')")
    @GetMapping("/admin/count")
    public ResponseEntity<Long> getTotalPlants() {

        log.info("Received total plants count request");

        long totalPlants = service.getTotalPlants();

        log.info("Total plants count retrieved. Count={}", totalPlants);

        return ResponseEntity.ok(totalPlants);
    }

    private void validateInternalService(String providedSecret) {

        if (providedSecret == null ||
                !MessageDigest.isEqual(
                        internalServiceSecret.getBytes(StandardCharsets.UTF_8),
                        providedSecret.getBytes(StandardCharsets.UTF_8))) {

            log.warn("Internal service authentication failed");

            throw new ResponseStatusException(
                    FORBIDDEN, "Internal service access denied");
        }

        log.debug("Internal service authentication successful");
    }

    @PostMapping("/internal/reservations")
    public ResponseEntity<Void> reserveStock(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request) {

        log.info("Received internal stock reservation request. OrderId={}, PlantId={}, Quantity={}",
                request.getOrderId(),
                request.getPlantId(),
                request.getQuantity());

        validateInternalService(secret);

        service.reserveStock(
                request.getOrderId(),
                request.getPlantId(),
                request.getQuantity()
        );

        log.info("Internal stock reservation completed. OrderId={}, PlantId={}",
                request.getOrderId(), request.getPlantId());

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/internal/reservations/confirm")
    public ResponseEntity<Void> confirmReservation(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request) {

        log.info("Received internal reservation confirmation request. OrderId={}, PlantId={}",
                request.getOrderId(), request.getPlantId());

        validateInternalService(secret);

        service.confirmReservation(
                request.getOrderId(),
                request.getPlantId()
        );

        log.info("Internal reservation confirmation completed. OrderId={}, PlantId={}",
                request.getOrderId(), request.getPlantId());

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/internal/reservations/release")
    public ResponseEntity<Void> releaseReservation(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request) {

        log.info("Received internal reservation release request. OrderId={}, PlantId={}",
                request.getOrderId(), request.getPlantId());

        validateInternalService(secret);

        service.releaseReservation(
                request.getOrderId(),
                request.getPlantId()
        );

        log.info("Internal reservation release completed. OrderId={}, PlantId={}",
                request.getOrderId(), request.getPlantId());

        return ResponseEntity.noContent().build();
    }
    
    @PutMapping("/internal/reservations/restore-confirmed")
    public ResponseEntity<Void> restoreConfirmedReservation(
            @RequestHeader("X-Internal-Service-Key") String secret,
            @RequestBody ReservationRequest request) {

        log.info(
            "Received confirmed reservation restoration request. OrderId={}, PlantId={}",
            request.getOrderId(),
            request.getPlantId()
        );

        validateInternalService(secret);

        service.restoreConfirmedReservation(
            request.getOrderId(),
            request.getPlantId()
        );

        log.info(
            "Confirmed reservation restoration completed. OrderId={}, PlantId={}",
            request.getOrderId(),
            request.getPlantId()
        );

        return ResponseEntity.noContent().build();
    }
    

@GetMapping("/search")
public ResponseEntity<Page<PlantResponse>> searchPlants(

        @RequestParam(required = false) String keyword,

        @RequestParam(required = false) String category,

        @RequestParam(required = false) Double minPrice,

        @RequestParam(required = false) Double maxPrice,

        @RequestParam(defaultValue = "0") int page,

        @RequestParam(defaultValue = "10") int size,

        @RequestParam(defaultValue = "id") String sortBy,

        @RequestParam(defaultValue = "asc") String direction) {

    log.info(
            "Received plant search request. Keyword={}, Category={}, MinPrice={}, MaxPrice={}",
            keyword, category, minPrice, maxPrice
    );

    if (page < 0 || size < 1 || size > 100) {
        throw new IllegalArgumentException(
                "Page must be non-negative and size must be between 1 and 100"
        );
    }

    // Allow only supported sort fields
    List<String> allowedSortFields = List.of(
            "id", "plantName", "price", "stock"
    );

    if (!allowedSortFields.contains(sortBy)) {
        throw new IllegalArgumentException(
                "Invalid sort field: " + sortBy
        );
    }

    Sort.Direction sortDirection;

    try {
        sortDirection = Sort.Direction.fromString(direction);
    } catch (IllegalArgumentException ex) {
        throw new IllegalArgumentException(
                "Direction must be either asc or desc"
        );
    }

    Pageable pageable = PageRequest.of(
            page,
            size,
            Sort.by(sortDirection, sortBy)
    );

    Page<PlantResponse> response = service.searchPlants(
            keyword,
            category,
            minPrice,
            maxPrice,
            pageable
    );

    return ResponseEntity.ok(response);
}

}
