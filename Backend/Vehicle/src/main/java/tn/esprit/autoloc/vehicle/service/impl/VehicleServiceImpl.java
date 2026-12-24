package tn.esprit.autoloc.vehicle.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.vehicle.dto.VehicleDto;
import tn.esprit.autoloc.vehicle.entity.Model;
import tn.esprit.autoloc.vehicle.entity.Vehicle;
import tn.esprit.autoloc.vehicle.entity.VehicleStatus;
import tn.esprit.autoloc.vehicle.exception.ResourceNotFoundException;
import tn.esprit.autoloc.vehicle.exception.ResourceAlreadyExistsException;
import tn.esprit.autoloc.vehicle.mapper.VehicleMapper;
import tn.esprit.autoloc.vehicle.repository.ModelRepository;
import tn.esprit.autoloc.vehicle.repository.VehicleRepository;
import tn.esprit.autoloc.vehicle.service.VehicleService;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final ModelRepository modelRepository;
    private final VehicleMapper vehicleMapper;

    @Override
    public VehicleDto create(VehicleDto vehicleDto) {
        Model model = modelRepository.findById(vehicleDto.getModelId())
                .orElseThrow(() -> new ResourceNotFoundException("Model not found with id: " + vehicleDto.getModelId()));

        if (vehicleRepository.existsByVin(vehicleDto.getVin())) {
            throw new ResourceAlreadyExistsException("Vehicle with VIN '" + vehicleDto.getVin() + "' already exists");
        }

        if (vehicleRepository.existsByLicensePlate(vehicleDto.getLicensePlate())) {
            throw new ResourceAlreadyExistsException("Vehicle with license plate '" + vehicleDto.getLicensePlate() + "' already exists");
        }

        Vehicle vehicle = vehicleMapper.toEntity(vehicleDto);
        vehicle.setModel(model);
        if (vehicle.getAvailable() == null) {
            vehicle.setAvailable(true);
        }
        Vehicle savedVehicle = vehicleRepository.save(vehicle);
        return vehicleMapper.toDto(savedVehicle);
    }

    @Override
    public VehicleDto update(Long id, VehicleDto vehicleDto) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));

        Model model = modelRepository.findById(vehicleDto.getModelId())
                .orElseThrow(() -> new ResourceNotFoundException("Model not found with id: " + vehicleDto.getModelId()));

        if (!vehicle.getVin().equals(vehicleDto.getVin()) && vehicleRepository.existsByVin(vehicleDto.getVin())) {
            throw new ResourceAlreadyExistsException("Vehicle with VIN '" + vehicleDto.getVin() + "' already exists");
        }

        if (!vehicle.getLicensePlate().equals(vehicleDto.getLicensePlate()) && 
            vehicleRepository.existsByLicensePlate(vehicleDto.getLicensePlate())) {
            throw new ResourceAlreadyExistsException("Vehicle with license plate '" + vehicleDto.getLicensePlate() + "' already exists");
        }

        vehicleMapper.updateEntityFromDto(vehicleDto, vehicle);
        vehicle.setModel(model);
        Vehicle updatedVehicle = vehicleRepository.save(vehicle);
        return vehicleMapper.toDto(updatedVehicle);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleDto findById(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return vehicleMapper.toDto(vehicle);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDto> findAll() {
        return vehicleRepository.findAll().stream()
                .map(vehicleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDto> findByModelId(Long modelId) {
        return vehicleRepository.findByModelId(modelId).stream()
                .map(vehicleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDto> findAvailable() {
        return vehicleRepository.findByAvailableTrue().stream()
                .map(vehicleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDto> findByStatus(String status) {
        return vehicleRepository.findByStatus(status).stream()
                .map(vehicleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDto> findByOwnerId(Long ownerId) {
        return vehicleRepository.findByOwnerIdAndVehicleStatusIn(
                ownerId, List.of(VehicleStatus.DRAFT, VehicleStatus.PUBLISHED,
                        VehicleStatus.RESERVED, VehicleStatus.SOLD)).stream()
                .map(vehicleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        vehicleRepository.delete(vehicle);
    }

    @Override
    public void updateAvailability(Long id, Boolean available) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        vehicle.setAvailable(available);
        vehicleRepository.save(vehicle);
    }
}
