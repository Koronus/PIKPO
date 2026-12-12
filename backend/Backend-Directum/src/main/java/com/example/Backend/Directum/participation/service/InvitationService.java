package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final InvitationRepository invitationRepository;
    private final EmployeeDirectory employeeDirectory;

    public InvitationService(InvitationRepository invitationRepository,
                             EmployeeDirectory employeeDirectory) {
        this.invitationRepository = invitationRepository;
        this.employeeDirectory = employeeDirectory;
    }

    @Transactional
    public List<Invitation> createForSurvey(Survey survey, List<ParticipantSpec> participants) {
        List<Invitation> invitations = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (ParticipantSpec participant : participants) {
            if (!seen.add(participant.employeeId())) {
                continue;
            }
            var employee = employeeDirectory.require(participant.employeeId());
            if (!employee.isActive()) {
                throw ApiException.badRequest("Нельзя пригласить неактивного сотрудника: "
                        + employee.getFullName());
            }
            Invitation invitation = new Invitation();
            invitation.setSurvey(survey);
            invitation.setEmployee(employee);
            invitation.setToken(newToken());
            invitation.setStatus(InvitationStatus.INVITED);
            invitation.setInvitedAt(Instant.now());
            invitation.setEvaluatorCategory(participant.category());
            invitations.add(invitation);
        }
        return invitationRepository.saveAll(invitations);
    }

    public Invitation findByToken(String token) {
        return invitationRepository.findByToken(token)
                .orElseThrow(() -> ApiException.forbidden("Ссылка недействительна"));
    }

    public List<Invitation> bySurvey(UUID surveyId) {
        return invitationRepository.findBySurveyIdOrderByInvitedAtAsc(surveyId);
    }

    @Transactional
    public void markSent(Invitation invitation) {
        invitation.setStatus(InvitationStatus.SENT);
        invitation.setSentAt(Instant.now());
        invitationRepository.save(invitation);
    }

    @Transactional
    public void markReminded(Invitation invitation) {
        invitation.setStatus(InvitationStatus.REMINDED);
        invitation.setRemindedAt(Instant.now());
        invitationRepository.save(invitation);
    }

    @Transactional
    public void markCompleted(Invitation invitation) {
        invitation.setStatus(InvitationStatus.COMPLETED);
        invitation.setCompletedAt(Instant.now());
        invitationRepository.save(invitation);
    }

    @Transactional
    public void markExpired(Invitation invitation) {
        invitation.setStatus(InvitationStatus.EXPIRED);
        invitationRepository.save(invitation);
    }

    private String newToken() {
        // 64 hex-символа энтропии — ссылка не подбирается перебором (NFR-01).
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            chars[i * 2] = HEX[value >>> 4];
            chars[i * 2 + 1] = HEX[value & 0x0F];
        }
        return new String(chars);
    }

    public record ParticipantSpec(UUID employeeId, EvaluatorCategory category) {
    }
}
