package com.example.Backend.Directum.participation.service;

import java.util.List;
import java.util.UUID;

public record SurveyLaunchedEvent(UUID surveyId, List<UUID> invitationIds, boolean sendEmails) {
}
