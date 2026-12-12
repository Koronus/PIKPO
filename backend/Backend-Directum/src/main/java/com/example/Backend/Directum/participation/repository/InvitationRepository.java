package com.example.Backend.Directum.participation.repository;

import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    Optional<Invitation> findByToken(String token);

    List<Invitation> findBySurveyIdOrderByInvitedAtAsc(UUID surveyId);

    List<Invitation> findBySurveyIdAndStatus(UUID surveyId, InvitationStatus status);

    List<Invitation> findBySurveyIdAndStatusIn(UUID surveyId, List<InvitationStatus> statuses);

    List<Invitation> findByEmployeeIdOrderByInvitedAtDesc(UUID employeeId);

    long countBySurveyId(UUID surveyId);

    long countBySurveyIdAndStatus(UUID surveyId, InvitationStatus status);

    long countBySurveyIdAndStatusIn(UUID surveyId, List<InvitationStatus> statuses);

    @Query("""
            select i from Invitation i
            where i.survey.status = com.example.Backend.Directum.survey.domain.SurveyStatus.ACTIVE
              and i.survey.endDate between :from and :to
              and i.status in :statuses
            """)
    List<Invitation> findForReminder(@Param("from") Instant from,
                                     @Param("to") Instant to,
                                     @Param("statuses") List<InvitationStatus> statuses);

    @Modifying
    @Query(value = "delete from invitations where survey_id = :surveyId", nativeQuery = true)
    void deleteBySurveyId(@Param("surveyId") UUID surveyId);
}
