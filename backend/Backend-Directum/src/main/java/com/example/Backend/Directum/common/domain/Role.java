package com.example.Backend.Directum.common.domain;

/**
 * Роли системы (FR-17). Иерархия прав:
 * HR -> все данные, MANAGER -> только свои подчинённые, EMPLOYEE -> только собственные приглашения.
 */
public enum Role {
    HR,
    MANAGER,
    EMPLOYEE
}
