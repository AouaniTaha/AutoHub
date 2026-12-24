package tn.esprit.autoloc.vehicle.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VehicleReservationExpiryJob {

    private final VehicleWorkflowService vehicleWorkflowService;

    @Scheduled(fixedDelayString = "${vehicle.reservation.expiry-scan-ms:60000}")
    public void releaseExpiredReservations() {
        vehicleWorkflowService.expireReservations();
    }
}
