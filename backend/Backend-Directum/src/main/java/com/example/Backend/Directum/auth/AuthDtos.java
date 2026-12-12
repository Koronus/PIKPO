package com.example.Backend.Directum.auth;

import com.example.Backend.Directum.common.domain.Role;

import java.util.UUID;

public class AuthDtos {

    public record LoginRequest(
            @jakarta.validation.constraints.Email(message = "Некорректный email")
            @jakarta.validation.constraints.NotBlank(message = "Укажите email")
            String email,
            @jakarta.validation.constraints.NotBlank(message = "Укажите пароль")
            String password
    ) {
    }

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInMinutes,
            UUID userId,
            String email,
            String fullName,
            Role role
    ) {
    }

    public record MeResponse(UUID id, String email, String fullName, Role role) {
    }
}
