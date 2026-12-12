package com.example.Backend.Directum.participation.repository;

import com.example.Backend.Directum.participation.domain.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

    List<Answer> findByInvitationId(UUID invitationId);

    List<Answer> findByInvitationSurveyId(UUID surveyId);

    List<Answer> findByQuestionId(UUID questionId);

    long countByInvitationSurveyId(UUID surveyId);

    boolean existsByInvitationIdAndQuestionId(UUID invitationId, UUID questionId);

    @Modifying
    @Query(value = "delete from answers where invitation_id in "
            + "(select id from invitations where survey_id = :surveyId)", nativeQuery = true)
    void deleteBySurveyId(@Param("surveyId") UUID surveyId);
}
