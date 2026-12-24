package tn.esprit.autoloc.vehicle.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.autoloc.vehicle.entity.Vehicle;
import tn.esprit.autoloc.vehicle.entity.VehicleStatus;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    Optional<Vehicle> findByVin(String vin);
    Optional<Vehicle> findByLicensePlate(String licensePlate);
    List<Vehicle> findByModelId(Long modelId);
    List<Vehicle> findByAvailableTrue();
    List<Vehicle> findByStatus(String status);
    boolean existsByVin(String vin);
    boolean existsByLicensePlate(String licensePlate);
    long countByOwnerIdAndVehicleStatus(Long ownerId, VehicleStatus vehicleStatus);
    List<Vehicle> findByVehicleStatusAndReservationExpiresAtBefore(VehicleStatus vehicleStatus, LocalDateTime expiresAt);
    List<Vehicle> findByOwnerIdAndVehicleStatusIn(Long ownerId, List<VehicleStatus> statuses);
}
