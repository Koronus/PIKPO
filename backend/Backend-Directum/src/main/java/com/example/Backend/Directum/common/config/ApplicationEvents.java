package com.example.Backend.Directum.common.config;

import com.example.Backend.Directum.common.audit.AuditEventListener;
import com.example.Backend.Directum.notification.service.SurveyLaunchEmailListener;
import com.example.Backend.Directum.participation.service.SurveyCompletionListener;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executor;

@Component
public final class ApplicationEvents {
    public final ObserverConfig observers = new ObserverConfig();

    @Component
    static class Startup {
        Startup(ApplicationEvents events, AuditEventListener audit,
                SurveyCompletionListener completion, SurveyLaunchEmailListener mail,
                @Qualifier("taskExecutor") Executor executor) {
            events.observers.register(audit, completion, mail, executor);
        }
    }
}
