package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.salonservice.SalonService;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

public record AppointmentResponse(
        Long id,
        Long technicianId,
        String technicianName,
        Long clientId,
        String clientName,
        LocalDateTime startAt,
        LocalDateTime endAt,
        Set<Long> serviceIds,
        AppointmentStatus status
) {

    public static AppointmentResponse from(Appointment appointment) {
        Set<Long> serviceIds = new HashSet<>();
        for (SalonService service : appointment.getServices()) {
            serviceIds.add(service.getId());
        }

        return new AppointmentResponse(
                appointment.getId(),
                appointment.getTechnician().getId(),
                appointment.getTechnician().getDisplayName(),
                appointment.getClient().getId(),
                appointment.getClient().getFullName(),
                appointment.getStartAt(),
                appointment.getEndAt(),
                serviceIds,
                appointment.getStatus()
        );
    }
}
