package tn.esprit.autoloc.appointement.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.appointement.model.Appointment;
import tn.esprit.autoloc.appointement.model.AppointmentStatus;

import java.util.List;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    List<Appointment> findByCustomerId(UUID customerId);
    List<Appointment> findByGarageId(Long garageId);
    List<Appointment> findByStatus(AppointmentStatus status);
}
