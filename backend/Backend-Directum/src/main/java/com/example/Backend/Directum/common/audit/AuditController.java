package com.example.Backend.Directum.common.audit;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/audit")
public class AuditController {

    private final AuditLogRepository repository;

    public AuditController(AuditLogRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @PreAuthorize("hasRole('HR')")
    public List<AuditEntry> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return repository.findTop200ByOrderByCreatedAtDesc().stream()
                .map(AuditEntry::from)
                .toList();
    }

    public record AuditEntry(
            UUID id,
            UUID actorId,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            String details,
            Instant createdAt
    ) {
        static AuditEntry from(AuditLog log) {
            return new AuditEntry(log.getId(), log.getActorId(), log.getActorRole(),
                    log.getAction(), log.getEntityType(), log.getEntityId(),
                    log.getDetails(), log.getCreatedAt());
        }
    }
}
