package com.example.Backend.Directum.survey.service;

/**
 * Порт очистки связанных данных опроса. Реализуется модулем participation,
 * чтобы модуль survey не зависел от его репозиториев (ADR-005).
 */
public interface ParticipationCleanupPort {

    void deleteAllForSurvey(java.util.UUID surveyId);
}
