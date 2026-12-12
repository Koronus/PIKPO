package com.example.Backend.Directum.common.audit;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.common.security.SecurityUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Facade для публикации событий аудита. Бизнес-код не зависит от хранения журнала.
 */
@Service
public class AuditService {

    private final ApplicationEventPublisher publisher;

    public AuditService(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void record(String action, String entityType, String entityId, String details) {
        Optional<AuthenticatedUser> actor = SecurityUtils.currentUser();
        publisher.publishEvent(new AuditEvent(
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
        publisher.publishEvent(new AuditEvent(
                null, "SYSTEM", action, entityType, entityId, details, java.time.Instant.now()
        ));
    }
}
