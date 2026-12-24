package tn.esprit.autoloc.vehicle.service;

import tn.esprit.autoloc.vehicle.dto.VehicleDto;

import java.util.List;

public interface VehicleService {
    VehicleDto create(VehicleDto vehicleDto);
    VehicleDto update(Long id, VehicleDto vehicleDto);
    VehicleDto findById(Long id);
    List<VehicleDto> findAll();
    List<VehicleDto> findByModelId(Long modelId);
    List<VehicleDto> findAvailable();
    List<VehicleDto> findByStatus(String status);
    List<VehicleDto> findByOwnerId(Long ownerId);
    void delete(Long id);
    void updateAvailability(Long id, Boolean available);
}
