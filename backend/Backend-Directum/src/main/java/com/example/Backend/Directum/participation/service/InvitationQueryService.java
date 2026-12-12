package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.survey.web.SurveyDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Read-model приглашений: используется survey/results модулями без доступа к их репозиториям.
 */
@Service
@Transactional(readOnly = true)
public class InvitationQueryService {

    private final InvitationRepository invitationRepository;

    public InvitationQueryService(InvitationRepository invitationRepository) {
        this.invitationRepository = invitationRepository;
    }

    public List<Invitation> bySurvey(UUID surveyId) {
        return invitationRepository.findBySurveyIdOrderByInvitedAtAsc(surveyId);
    }

    public List<Invitation> byEmployee(UUID employeeId) {
        return invitationRepository.findByEmployeeIdOrderByInvitedAtDesc(employeeId);
    }

    public Invitation byId(UUID id) {
        return invitationRepository.findById(id).orElse(null);
    }

    public Set<UUID> employeeIds(UUID surveyId) {
        return invitationRepository.findBySurveyIdOrderByInvitedAtAsc(surveyId).stream()
                .map(invitation -> invitation.getEmployee().getId())
                .collect(Collectors.toSet());
    }

    public boolean hasInvitationFor(UUID surveyId, UUID employeeId) {
        return invitationRepository.findBySurveyIdOrderByInvitedAtAsc(surveyId).stream()
                .anyMatch(invitation -> invitation.getEmployee().getId().equals(employeeId));
    }

    public SurveyDtos.SurveyStatsDto stats(UUID surveyId) {
        long invited = invitationRepository.countBySurveyId(surveyId);
        long sent = invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.SENT)
                + invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.REMINDED)
                + invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.COMPLETED);
        long reminded = invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.REMINDED);
        long completed = invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.COMPLETED);
        double rate = invited == 0 ? 0 : (double) completed * 100.0 / invited;
        return new SurveyDtos.SurveyStatsDto(invited, sent, reminded, completed, invited,
                Math.round(rate * 10.0) / 10.0);
    }

    public long completedCount(UUID surveyId) {
        return invitationRepository.countBySurveyIdAndStatus(surveyId, InvitationStatus.COMPLETED);
    }

    public long invitedCount(UUID surveyId) {
        return invitationRepository.countBySurveyId(surveyId);
    }

    public long pendingCount(UUID surveyId) {
        return invitationRepository.countBySurveyIdAndStatusIn(surveyId,
                List.of(InvitationStatus.INVITED, InvitationStatus.SENT, InvitationStatus.REMINDED));
    }
}
