package io.github.denison9.nailappointments.availability;

import java.time.LocalDateTime;

public record AvailabilityWindow(LocalDateTime from, LocalDateTime to) {
}
