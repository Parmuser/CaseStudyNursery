package com.example.PlantService.Mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

import com.example.PlantService.Dto.PlantRequest;
import com.example.PlantService.Dto.PlantResponse;
import com.example.PlantService.Entity.Plant;

@Mapper(componentModel = "spring")
public interface PlantMapper {

    Plant toEntity(PlantRequest request);

    PlantResponse toResponse(Plant plant);

    void updatePlantFromRequest(PlantRequest request, @MappingTarget Plant plant);
}
