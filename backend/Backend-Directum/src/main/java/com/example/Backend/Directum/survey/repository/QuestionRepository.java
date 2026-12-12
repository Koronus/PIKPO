package com.example.Backend.Directum.survey.repository;

import com.example.Backend.Directum.survey.domain.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    List<Question> findBySurveyIdOrderByOrderIndexAsc(UUID surveyId);
}
