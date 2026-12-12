package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.repository.AnswerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Read-model ответов для аналитики и экспорта.
 */
@Service
@Transactional(readOnly = true)
public class AnswerQueryService {

    private final AnswerRepository answerRepository;

    public AnswerQueryService(AnswerRepository answerRepository) {
        this.answerRepository = answerRepository;
    }

    public List<Answer> bySurvey(UUID surveyId) {
        return answerRepository.findByInvitationSurveyId(surveyId);
    }

    public List<Answer> byInvitationIds(Collection<UUID> invitationIds) {
        if (invitationIds == null || invitationIds.isEmpty()) {
            return List.of();
        }
        Set<UUID> ids = Set.copyOf(invitationIds);
        return answerRepository.findAll().stream()
                .filter(answer -> ids.contains(answer.getInvitation().getId()))
                .toList();
    }

    public long countBySurvey(UUID surveyId) {
        return answerRepository.countByInvitationSurveyId(surveyId);
    }
}
