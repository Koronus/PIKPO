package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.repository.AnswerRepository;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.survey.service.ParticipationCleanupPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ParticipationCleanupService implements ParticipationCleanupPort {

    private final AnswerRepository answerRepository;
    private final InvitationRepository invitationRepository;

    public ParticipationCleanupService(AnswerRepository answerRepository,
                                       InvitationRepository invitationRepository) {
        this.answerRepository = answerRepository;
        this.invitationRepository = invitationRepository;
    }

    /**
     * Удаляем в строгом порядке «ответы → приглашения», делая flush после
     * каждого шага. Иначе Hibernate может удалить вопросы (каскад от опроса)
     * раньше ответов и получить нарушение FK answers.question_id.
     */
    @Override
    @Transactional
    public void deleteAllForSurvey(UUID surveyId) {
        List<Answer> answers = answerRepository.findByInvitationSurveyId(surveyId);
        if (!answers.isEmpty()) {
            answerRepository.deleteAll(answers);
            answerRepository.flush();
        }
        var invitations = invitationRepository.findBySurveyIdOrderByInvitedAtAsc(surveyId);
        if (!invitations.isEmpty()) {
            invitationRepository.deleteAll(invitations);
            invitationRepository.flush();
        }
    }
}
