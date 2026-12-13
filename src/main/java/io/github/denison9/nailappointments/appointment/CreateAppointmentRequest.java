package io.github.denison9.nailappointments.appointment;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;
import java.util.Set;

public record CreateAppointmentRequest(
        @NotNull Long technicianId,
        @NotNull Long clientId,
        @NotNull LocalDateTime startAt,
        @NotEmpty Set<Long> serviceIds,
        @Positive @Max(AppointmentService.MAX_DURATION_MINUTES) Integer durationMinutes,
        Boolean confirmWarnings
) {
}
