package com.taskmanager.dto;

public record LoginResponse(
        Long id,
        String username,
        String email,
        String accessToken,
        String tokenType,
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
