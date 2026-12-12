package com.example.Backend.Directum.automation.repository;

import com.example.Backend.Directum.automation.domain.EventRule;
import com.example.Backend.Directum.automation.domain.EventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventRuleRepository extends JpaRepository<EventRule, UUID> {

    List<EventRule> findAllByOrderByCreatedAtDesc();

    List<EventRule> findByActiveTrueAndEventType(EventType eventType);

    List<EventRule> findByActiveTrueAndEventTypeIn(List<EventType> eventTypes);
}
