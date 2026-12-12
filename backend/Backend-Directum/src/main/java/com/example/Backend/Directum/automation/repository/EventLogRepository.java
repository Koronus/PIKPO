package com.example.Backend.Directum.automation.repository;

import com.example.Backend.Directum.automation.domain.EventLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventLogRepository extends JpaRepository<EventLog, UUID> {

    List<EventLog> findTop200ByOrderByCreatedAtDesc();
}
