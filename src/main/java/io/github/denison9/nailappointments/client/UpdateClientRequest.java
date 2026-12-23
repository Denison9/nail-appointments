package io.github.denison9.nailappointments.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateClientRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Size(max = 30) String phone
) {
}
