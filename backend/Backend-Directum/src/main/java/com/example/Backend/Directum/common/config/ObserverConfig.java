package com.example.Backend.Directum.common.config;

import com.example.Backend.Directum.common.audit.AuditEvent;
import com.example.Backend.Directum.common.audit.AuditEventListener;
import com.example.Backend.Directum.common.events.Subject;
import com.example.Backend.Directum.notification.service.SurveyLaunchEmailListener;
import com.example.Backend.Directum.participation.service.InvitationCompletedEvent;
import com.example.Backend.Directum.participation.service.SurveyCompletionListener;
import com.example.Backend.Directum.participation.service.SurveyLaunchedEvent;

import java.util.concurrent.Executor;

public final class ObserverConfig {
    public final Subject<AuditEvent> auditEvents = new Subject<>();
    public final Subject<InvitationCompletedEvent> completionEvents = new Subject<>();
    public final Subject<SurveyLaunchedEvent> launchEvents = new Subject<>();

    public void register(AuditEventListener audit, SurveyCompletionListener completion,
                         SurveyLaunchEmailListener mail, Executor executor) {
        auditEvents.subscribe(audit::onAuditEvent);
        completionEvents.subscribe(completion::onInvitationCompleted);
        launchEvents.subscribe(event -> AfterCommit.run(() ->
                executor.execute(() -> mail.onSurveyLaunched(event))));
    }
}
