package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.survey.domain.SurveyStatus;

/**
 * Набор конкретных проверок для цепочки (Chain of Responsibility).
 */
public final class InvitationChecks {

    private InvitationChecks() {
    }

    public static final class TokenResolvedCheck extends AbstractInvitationCheck {
        @Override
        public void check(InvitationContext context) {
            if (context.invitation() == null) {
                throw ApiException.forbidden("Ссылка недействительна");
            }
            checkNext(context);
        }
    }

    public static final class NotCompletedCheck extends AbstractInvitationCheck {
        @Override
        public void check(InvitationContext context) {
            if (context.invitation().getStatus() == InvitationStatus.COMPLETED) {
                throw ApiException.forbidden("Вы уже прошли опрос");
            }
            checkNext(context);
        }
    }

    public static final class SurveyStateCheck extends AbstractInvitationCheck {
        @Override
        public void check(InvitationContext context) {
            var survey = context.invitation().getSurvey();
            if (survey == null) {
                throw ApiException.forbidden("Ссылка недействительна");
            }
            if (survey.getStatus() == SurveyStatus.EXPIRED
                    || survey.getStatus() == SurveyStatus.COMPLETED
                    || context.now().isAfter(survey.getEndDate())) {
                throw ApiException.forbidden("Срок прохождения опроса истёк");
            }
            if (survey.getStatus() != SurveyStatus.ACTIVE) {
                throw ApiException.forbidden("Опрос недоступен для прохождения");
            }
            checkNext(context);
        }
    }

    public static final class StartDateCheck extends AbstractInvitationCheck {
        @Override
        public void check(InvitationContext context) {
            var survey = context.invitation().getSurvey();
            if (survey.getStartDate() != null && context.now().isBefore(survey.getStartDate())) {
                throw ApiException.forbidden("Опрос ещё не начался");
            }
            checkNext(context);
        }
    }

    public static final class DeadlineCheck extends AbstractInvitationCheck {
        @Override
        public void check(InvitationContext context) {
            var survey = context.invitation().getSurvey();
            if (survey.getEndDate() != null && !context.now().isBefore(survey.getEndDate())) {
                throw ApiException.forbidden("Срок прохождения опроса истёк");
            }
            if (context.invitation().getStatus() == InvitationStatus.EXPIRED) {
                throw ApiException.forbidden("Срок прохождения опроса истёк");
            }
            checkNext(context);
        }
    }
}
