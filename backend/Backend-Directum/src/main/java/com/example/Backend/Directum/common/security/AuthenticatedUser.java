package com.example.Backend.Directum.common.security;

import com.example.Backend.Directum.common.domain.Role;

import java.io.Serializable;
import java.util.UUID;

/**
 * Аутентифицированный пользователь (principal), который кладётся в SecurityContext.
 * Содержит только идентификатор, email и роль — без ПДн в токене (ADR-003).
 */
public record AuthenticatedUser(UUID id, String email, Role role) implements Serializable {
}
