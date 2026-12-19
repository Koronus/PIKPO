package com.example.Backend.Directum.common.audit;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.common.security.SecurityUtils;
import com.example.Backend.Directum.common.config.ApplicationEvents;
import com.example.Backend.Directum.common.events.Subject;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Facade для публикации событий аудита. Бизнес-код не зависит от хранения журнала.
 */
@Service
public class AuditService {

    private final Subject<AuditEvent> publisher;

    public AuditService(ApplicationEvents events) {
        this.publisher = events.observers.auditEvents;
    }

    public void record(String action, String entityType, String entityId, String details) {
        Optional<AuthenticatedUser> actor = SecurityUtils.currentUser();
        publisher.publish(new AuditEvent(
                actor.map(AuthenticatedUser::id).orElse(null),
                actor.map(u -> u.role().name()).orElse("SYSTEM"),
                action,
                entityType,
                entityId,
                details,
                java.time.Instant.now()
        ));
    }

    public void recordSystem(String action, String entityType, String entityId, String details) {
        publisher.publish(new AuditEvent(
                null, "SYSTEM", action, entityType, entityId, details, java.time.Instant.now()
        ));
    }
}
