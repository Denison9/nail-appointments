package io.github.denison9.nailappointments.client;

import jakarta.validation.constraints.NotBlank;

public record CreateClientRequest(@NotBlank String fullName, @NotBlank String phone) {
}