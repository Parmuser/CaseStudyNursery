
package com.example.PlantService.Serviceimpl;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.example.PlantService.CustomException.ResourceNotFoundException;
import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;
import com.example.PlantService.Entity.Plant;
import com.example.PlantService.Entity.PlantReservation;
import com.example.PlantService.Entity.ReservationStatus;
import com.example.PlantService.Mapper.PlantMapper;
import com.example.PlantService.Repository.PlantRepository;
import com.example.PlantService.Repository.PlantReservationRepository;
import com.example.PlantService.Service.PlantService;

import jakarta.persistence.criteria.Predicate;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PlantServiceImpl implements PlantService {

    private static final Logger log =
            LoggerFactory.getLogger(PlantServiceImpl.class);

    private final PlantRepository repo;
    private final PlantMapper mapper;
    private final PlantReservationRepository reservationRepo;

    @Override
    public PlantResponse createPlant(PlantRequest request) {

        log.info("Creating new plant");

        Plant plant = mapper.toEntity(request);
        plant = repo.save(plant);

        log.info("Plant created successfully. PlantId={}, PlantName={}",
                plant.getId(), plant.getPlantName());

        return mapper.toResponse(plant);
    }

    @Override
    public PlantResponse getPlantById(Long id) {

        log.info("Fetching plant by ID. PlantId={}", id);

        Plant plant = repo.findById(id)
                .orElseThrow(() -> {
                    log.error("Plant not found. PlantId={}", id);
                    return new ResourceNotFoundException(
                            "Plant not found by id: " + id);
                });

        log.info("Plant retrieved successfully. PlantId={}", id);

        return mapper.toResponse(plant);
    }

    @Override
    public List<PlantResponse> getAllPlants() {

        log.info("Fetching all plants");

        List<PlantResponse> plants = repo.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();

        log.info("All plants retrieved. Count={}", plants.size());

        return plants;
    }

    @Override
    public PlantResponse updatePlant(Long id, PlantRequest request) {

        log.info("Updating plant. PlantId={}", id);

        Plant plant = repo.findById(id)
                .orElseThrow(() -> {
                    log.error("Plant not found for update. PlantId={}", id);
                    return new ResourceNotFoundException(
                            "Plant not found with id: " + id);
                });

        mapper.updatePlantFromRequest(request, plant);

        plant = repo.save(plant);

        log.info("Plant updated successfully. PlantId={}", id);

        return mapper.toResponse(plant);
    }

    @Override
    public void deletePlant(Long id) {

        log.info("Deleting plant. PlantId={}", id);

        Plant plant = repo.findById(id)
                .orElseThrow(() -> {
                    log.error("Plant not found for deletion. PlantId={}", id);
                    return new ResourceNotFoundException(
                            "Plant not found by Id: " + id);
                });

        repo.delete(plant);

        log.info("Plant deleted successfully. PlantId={}", id);
    }

    @Override
    public long getTotalPlants() {

        log.debug("Fetching total plant count");

        return repo.count();
    }

    @Override
    @Transactional
    public void reserveStock(Long orderId, Long plantId, Integer quantity) {

        log.info("========== RESERVE STOCK METHOD REACHED ==========");
        log.info("OrderId={}, PlantId={}, Quantity={}",
                orderId, plantId, quantity);

        if (quantity == null || quantity <= 0) {

            log.warn("Reservation failed: Invalid quantity. OrderId={}, PlantId={}, Quantity={}",
                    orderId, plantId, quantity);

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        log.debug("Fetching plant with pessimistic lock. PlantId={}", plantId);

        Plant plant = repo.findByIdForUpdate(plantId)
                .orElseThrow(() -> {
                    log.error("Reservation failed: Plant not found. PlantId={}",
                            plantId);
                    return new RuntimeException("Plant not found: " + plantId);
                });

        log.info("Plant found. PlantName={}, AvailableStock={}",
                plant.getPlantName(), plant.getStock());

        var existingReservation =
                reservationRepo.findByOrderIdAndPlantId(orderId, plantId);

        if (existingReservation.isPresent()) {

            PlantReservation reservation = existingReservation.get();

            log.info("Existing reservation found. OrderId={}, PlantId={}, Status={}",
                    orderId, plantId, reservation.getStatus());

            if (reservation.getStatus() == ReservationStatus.RESERVED
                    || reservation.getStatus() == ReservationStatus.CONFIRMED) {

                log.info("Reservation already exists. No additional stock deduction. OrderId={}, PlantId={}",
                        orderId, plantId);

                return;
            }

            log.warn("Reservation failed: Reservation was already released. OrderId={}, PlantId={}",
                    orderId, plantId);

            throw new IllegalStateException(
                    "This reservation was already released and cannot be reused");
        }

        if (plant.getStock() == null || plant.getStock() < quantity) {

            log.warn("Reservation failed: Insufficient stock. PlantId={}, AvailableStock={}, RequestedQuantity={}",
                    plantId, plant.getStock(), quantity);

            throw new IllegalStateException(
                    "Insufficient stock for plant: " + plant.getPlantName());
        }

        plant.setStock(plant.getStock() - quantity);
        repo.save(plant);

        log.info("Stock updated. PlantId={}, RemainingStock={}",
                plantId, plant.getStock());

        PlantReservation reservation = PlantReservation.builder()
                .orderId(orderId)
                .plantId(plantId)
                .quantity(quantity)
                .status(ReservationStatus.RESERVED)
                .build();

        reservationRepo.save(reservation);

        log.info("Reservation saved successfully. OrderId={}, PlantId={}, Quantity={}",
                orderId, plantId, quantity);

        log.info("========== RESERVE STOCK COMPLETED ==========");
    }

    @Override
    @Transactional
    public void confirmReservation(Long orderId, Long plantId) {

        log.info("========== CONFIRM RESERVATION METHOD REACHED ==========");
        log.info("OrderId={}, PlantId={}", orderId, plantId);

        PlantReservation reservation = reservationRepo
                .findByOrderIdAndPlantId(orderId, plantId)
                .orElseThrow(() -> {
                    log.error("Confirm failed: Reservation not found. OrderId={}, PlantId={}",
                            orderId, plantId);
                    return new RuntimeException("Reservation not found");
                });

        log.info("Reservation found. OrderId={}, PlantId={}, Status={}",
                orderId, plantId, reservation.getStatus());

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {

            log.info("Reservation already confirmed. OrderId={}, PlantId={}",
                    orderId, plantId);

            return;
        }

        if (reservation.getStatus() != ReservationStatus.RESERVED) {

            log.warn("Confirm failed: Reservation is not in RESERVED status. OrderId={}, PlantId={}, Status={}",
                    orderId, plantId, reservation.getStatus());

            throw new IllegalStateException(
                    "Only reserved stock can be confirmed");
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservationRepo.save(reservation);

        log.info("Reservation confirmed successfully. OrderId={}, PlantId={}",
                orderId, plantId);

        log.info("========== CONFIRM RESERVATION COMPLETED ==========");
    }

    @Override
    @Transactional
    public void releaseReservation(Long orderId, Long plantId) {

        log.info("========== RELEASE RESERVATION METHOD REACHED ==========");
        log.info("OrderId={}, PlantId={}", orderId, plantId);

        PlantReservation reservation = reservationRepo
                .findByOrderIdAndPlantId(orderId, plantId)
                .orElseThrow(() -> {
                    log.error("Release failed: Reservation not found. OrderId={}, PlantId={}",
                            orderId, plantId);
                    return new RuntimeException("Reservation not found");
                });

        log.info("Reservation found. OrderId={}, PlantId={}, Status={}",
                orderId, plantId, reservation.getStatus());

        if (reservation.getStatus() == ReservationStatus.RELEASED) {

            log.info("Reservation already released. OrderId={}, PlantId={}",
                    orderId, plantId);

            return;
        }

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {

            log.warn("Release failed: Reservation already confirmed. OrderId={}, PlantId={}",
                    orderId, plantId);

            throw new IllegalStateException(
                    "Confirmed reservation cannot be released");
        }

        Plant plant = repo.findByIdForUpdate(plantId)
                .orElseThrow(() -> {
                    log.error("Release failed: Plant not found. PlantId={}",
                            plantId);
                    return new RuntimeException("Plant not found: " + plantId);
                });

        plant.setStock(plant.getStock() + reservation.getQuantity());
        repo.save(plant);

        reservation.setStatus(ReservationStatus.RELEASED);
        reservationRepo.save(reservation);

        log.info("Stock restored. PlantId={}, CurrentStock={}",
                plantId, plant.getStock());

        log.info("Reservation released successfully. OrderId={}, PlantId={}, ReleasedQuantity={}",
                orderId, plantId, reservation.getQuantity());

        log.info("========== RELEASE RESERVATION COMPLETED ==========");
    }
    
    @Override
    @Transactional
    public void restoreConfirmedReservation(Long orderId, Long plantId) {

        log.info(
            "Restoring confirmed reservation. OrderId={}, PlantId={}",
            orderId,
            plantId
        );

        PlantReservation reservation = reservationRepo
                .findByOrderIdAndPlantIdForUpdate(orderId, plantId)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Reservation not found for order: " + orderId
                    )
                );
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            log.info(
                "Reservation already released. OrderId={}, PlantId={}",
                orderId,
                plantId
            );
            return;
        }

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException(
                "Only confirmed reservations can be restored"
            );
        }

        Plant plant = repo.findByIdForUpdate(plantId)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Plant not found: " + plantId
                    )
                );

        plant.setStock(plant.getStock() + reservation.getQuantity());

        repo.save(plant);

        reservation.setStatus(ReservationStatus.RELEASED);
        reservationRepo.save(reservation);

        log.info(
            "Confirmed reservation restored. OrderId={}, PlantId={}, RestoredQuantity={}",
            orderId,
            plantId,
            reservation.getQuantity()
        );
    }
    

@Override
public Page<PlantResponse> searchPlants(
        String keyword,
        String category,
        Double minPrice,
        Double maxPrice,
        Pageable pageable) {

    log.info(
            "Searching plants. Keyword={}, Category={}, MinPrice={}, MaxPrice={}",
            keyword, category, minPrice, maxPrice
    );

    if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
        throw new IllegalArgumentException(
                "Minimum price cannot be greater than maximum price"
        );
    }

    Specification<Plant> specification = (root, query, criteriaBuilder) -> {

        List<Predicate> predicates = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {

            String searchKeyword =
                    "%" + keyword.trim().toLowerCase() + "%";

            Predicate namePredicate = criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("plantName")),
                    searchKeyword
            );

            Predicate categoryPredicate = criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("category")),
                    searchKeyword
            );

            Predicate descriptionPredicate = criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("description")),
                    searchKeyword
            );

            predicates.add(
                    criteriaBuilder.or(
                            namePredicate,
                            categoryPredicate,
                            descriptionPredicate
                    )
            );
        }

        if (category != null && !category.isBlank()) {

            predicates.add(
                    criteriaBuilder.equal(
                            criteriaBuilder.lower(root.get("category")),
                            category.trim().toLowerCase()
                    )
            );
        }

        if (minPrice != null) {

            predicates.add(
                    criteriaBuilder.ge(
                            root.<Number>get("price"),
                            minPrice
                    )
            );
        }

        if (maxPrice != null) {

            predicates.add(
                    criteriaBuilder.le(
                            root.<Number>get("price"),
                            maxPrice
                    )
            );
        }

        return criteriaBuilder.and(
                predicates.toArray(new Predicate[0])
        );
    };

    Page<PlantResponse> result = repo
            .findAll(specification, pageable)
            .map(mapper::toResponse);

    log.info(
            "Plant search completed. TotalElements={}, TotalPages={}",
            result.getTotalElements(),
            result.getTotalPages()
    );

    return result;
}

}
