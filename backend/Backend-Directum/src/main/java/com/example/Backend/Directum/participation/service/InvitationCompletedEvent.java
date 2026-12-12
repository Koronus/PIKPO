package com.example.Backend.Directum.participation.service;

import java.util.UUID;

public record InvitationCompletedEvent(UUID invitationId, UUID surveyId) {
}
