package tn.esprit.autoloc.vehicle.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.autoloc.vehicle.dto.VehicleDto;
import tn.esprit.autoloc.vehicle.entity.Vehicle;

@Component
public class VehicleMapper {

    public VehicleDto toDto(Vehicle vehicle) {
        if (vehicle == null) {
            return null;
        }
        VehicleDto dto = new VehicleDto();
        dto.setId(vehicle.getId());
        dto.setVin(vehicle.getVin());
        dto.setLicensePlate(vehicle.getLicensePlate());
        dto.setMileage(vehicle.getMileage());
        dto.setPrice(vehicle.getPrice());
        dto.setColor(vehicle.getColor());
        dto.setStatus(vehicle.getStatus());
        dto.setDescription(vehicle.getDescription());
        dto.setAvailable(vehicle.getAvailable());
        dto.setOwnerId(vehicle.getOwnerId());
        dto.setOwnerUuid(vehicle.getOwnerUuid());
        dto.setVehicleStatus(vehicle.getVehicleStatus());
        dto.setReservedBy(vehicle.getReservedBy());
        dto.setReservedByUuid(vehicle.getReservedByUuid());
        dto.setReservationExpiresAt(vehicle.getReservationExpiresAt());
        dto.setInspectionStatus(vehicle.getInspectionStatus());
        dto.setInspectionAppointmentId(vehicle.getInspectionAppointmentId());
        dto.setSoldAt(vehicle.getSoldAt());
        if (vehicle.getModel() != null) {
            dto.setModelId(vehicle.getModel().getId());
        }
        return dto;
    }

    public Vehicle toEntity(VehicleDto dto) {
        if (dto == null) {
            return null;
        }
        Vehicle vehicle = new Vehicle();
        vehicle.setVin(dto.getVin());
        vehicle.setLicensePlate(dto.getLicensePlate());
        vehicle.setMileage(dto.getMileage());
        vehicle.setPrice(dto.getPrice());
        vehicle.setColor(dto.getColor());
        vehicle.setStatus(dto.getStatus());
        vehicle.setDescription(dto.getDescription());
        vehicle.setAvailable(dto.getAvailable());
        vehicle.setOwnerId(dto.getOwnerId());
        vehicle.setOwnerUuid(dto.getOwnerUuid());
        return vehicle;
    }

    public void updateEntityFromDto(VehicleDto dto, Vehicle vehicle) {
        if (dto == null || vehicle == null) {
            return;
        }
        vehicle.setVin(dto.getVin());
        vehicle.setLicensePlate(dto.getLicensePlate());
        vehicle.setMileage(dto.getMileage());
        vehicle.setPrice(dto.getPrice());
        vehicle.setColor(dto.getColor());
        vehicle.setStatus(dto.getStatus());
        vehicle.setDescription(dto.getDescription());
        vehicle.setAvailable(dto.getAvailable());
        if (vehicle.getVehicleStatus() == tn.esprit.autoloc.vehicle.entity.VehicleStatus.DRAFT) {
            vehicle.setOwnerId(dto.getOwnerId());
            vehicle.setOwnerUuid(dto.getOwnerUuid());
        }
    }
}
