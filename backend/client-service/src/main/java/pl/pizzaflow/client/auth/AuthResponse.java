package pl.pizzaflow.client.auth;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        Long userId,
        String role,
        String fullName,
        String email) {
}
