package com.example.Backend.Directum.survey.repository;

import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SurveyRepository extends JpaRepository<Survey, UUID> {

    List<Survey> findAllByOrderByCreatedAtDesc();

    List<Survey> findByAuthorIdOrderByCreatedAtDesc(UUID authorId);

    List<Survey> findByStatusAndEndDateBefore(SurveyStatus status, Instant endDate);

    boolean existsByAutomationKey(String automationKey);

    @Query("select s from Survey s where s.status = :status and s.endDate <= :now")
    List<Survey> findExpired(@Param("status") SurveyStatus status, @Param("now") Instant now);
}
