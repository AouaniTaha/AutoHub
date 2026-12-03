package tn.esprit.autoloc.appointement.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.autoloc.appointement.model.AppointmentHistory;

import java.util.List;
import java.util.UUID;

public interface AppointmentHistoryRepository extends JpaRepository<AppointmentHistory, Long> {
    List<AppointmentHistory> findByAppointmentIdOrderByChangedAtAsc(UUID appointmentId);
}
