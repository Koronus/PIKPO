package com.example.Backend.Directum.notification.repository;

import com.example.Backend.Directum.notification.domain.MailLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MailLogRepository extends JpaRepository<MailLog, UUID> {

    List<MailLog> findBySurveyIdOrderByCreatedAtDesc(UUID surveyId);

    List<MailLog> findTop200ByOrderByCreatedAtDesc();
}
