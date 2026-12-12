package com.example.Backend.Directum.common.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Observer за событиями аудита: сохраняет их в БД в той же транзакции.
 * Если запись аудита невозможна, операция не должна «молча» терять факт действия —
 * исключение поднимается выше и откатывает бизнес-транзакцию.
 */
@Component
public class AuditEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);

    private final AuditLogRepository repository;

    public AuditEventListener(AuditLogRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    public void onAuditEvent(AuditEvent event) {
        AuditLog entry = new AuditLog();
        entry.setActorId(event.actorId());
        entry.setActorRole(event.actorRole());
        entry.setAction(event.action());
        entry.setEntityType(event.entityType());
        entry.setEntityId(event.entityId());
        entry.setDetails(event.details());
        entry.setCreatedAt(event.occurredAt());
        repository.save(entry);
        log.debug("Audit event recorded: action={}, entity={}", event.action(), event.entityType());
    }
}
