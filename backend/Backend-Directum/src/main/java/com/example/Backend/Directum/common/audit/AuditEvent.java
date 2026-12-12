package com.example.Backend.Directum.common.audit;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Событие аудита. Публикуется через {@link org.springframework.context.ApplicationEventPublisher}
 * и сохраняется слушателем — пример паттерна Observer (см. docs/PATTERNS.md).
 */
public record AuditEvent(
        UUID actorId,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        String details,
        Instant occurredAt
) {
    public AuditEvent {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(entityType, "entityType");
        if (occurredAt == null) {
            occurredAt = Instant.now();
        }
    }
}
