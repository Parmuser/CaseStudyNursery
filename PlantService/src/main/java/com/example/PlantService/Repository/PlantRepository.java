package com.example.PlantService.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.PlantService.Entity.Plant;

import jakarta.persistence.LockModeType;

public interface PlantRepository extends JpaRepository<Plant, Long>,JpaSpecificationExecutor<Plant>{

	 @Lock(LockModeType.PESSIMISTIC_WRITE)
	    @Query("SELECT p FROM Plant p WHERE p.id = :id")
	    Optional<Plant> findByIdForUpdate(@Param("id") Long id);
}
