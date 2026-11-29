package com.taskmanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Successful login result. The password is never returned.")
public record LoginResponse(
        @Schema(description = "Account identifier.")
        Long id,
        @Schema(description = "Account username.")
        String username,
        @Schema(description = "Account email.")
        String email,
        @Schema(
                description = "JWT access token. Supply its value to Swagger UI's Authorize control; it expires after expiresIn seconds.",
                accessMode = Schema.AccessMode.READ_ONLY)
        String accessToken,
        @Schema(description = "Authorization scheme.", example = "Bearer")
        String tokenType,
        @Schema(description = "Token lifetime in seconds.", example = "900")
        long expiresIn) {

    @Override
    public String toString() {
        return "LoginResponse[id=" + id
                + ", username=" + username
                + ", email=" + email
                + ", accessToken=[REDACTED]"
                + ", tokenType=" + tokenType
                + ", expiresIn=" + expiresIn
                + "]";
    }
}
