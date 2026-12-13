package io.github.denison9.nailappointments.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Τα όρια πιάνουν το λάθος στο 400 πριν φτάσει στη βάση (VARCHAR 255 → αλλιώς 500).
public record CreateClientRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Size(max = 30) String phone
) {
}
