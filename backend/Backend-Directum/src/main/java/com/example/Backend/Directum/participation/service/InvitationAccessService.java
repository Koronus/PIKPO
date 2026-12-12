package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Единая точка проверки доступности ссылки для GET и POST прохождения (FR-01, FR-14).
 */
@Service
@Transactional(readOnly = true)
public class InvitationAccessService {

    private final InvitationRepository invitationRepository;
    private final InvitationCheck chain;

    public InvitationAccessService(InvitationRepository invitationRepository) {
        this.invitationRepository = invitationRepository;
        InvitationCheck first = new InvitationChecks.TokenResolvedCheck();
        first.setNext(new InvitationChecks.NotCompletedCheck())
                .setNext(new InvitationChecks.SurveyStateCheck())
                .setNext(new InvitationChecks.StartDateCheck())
                .setNext(new InvitationChecks.DeadlineCheck());
        this.chain = first;
    }

    public Invitation requireAvailable(String token) {
        Invitation invitation = invitationRepository.findByToken(token).orElse(null);
        chain.check(new InvitationContext(token, invitation, Instant.now()));
        return invitation;
    }
}
