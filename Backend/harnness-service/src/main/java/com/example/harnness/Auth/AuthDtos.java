package com.example.harnness.Auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(@Email @NotBlank String email, @NotBlank String password) {}

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record GoogleTokenRequest(@NotBlank String credential) {}

    public record TokenResponse(String tokenType, String accessToken, String refreshToken, long expiresIn) {}
}
