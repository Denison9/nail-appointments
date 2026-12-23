package io.github.denison9.nailappointments.appointment;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record RescheduleAppointmentRequest(
        @NotNull Long technicianId,
        @NotNull LocalDateTime startAt,
        @NotNull @Positive @Max(720) Integer durationMinutes,
        Boolean confirmWarnings
) {
}
