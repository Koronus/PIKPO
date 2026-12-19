package com.example.Backend.Directum.common.config;

import com.example.Backend.Directum.common.audit.AuditEventListener;
import com.example.Backend.Directum.common.events.Subject;
import com.example.Backend.Directum.participation.service.SurveyCompletionListener;
import com.example.Backend.Directum.notification.service.SurveyLaunchEmailListener;
import com.example.Backend.Directum.participation.service.SurveyLaunchedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ObserverTest {
    @Test
    void publishesToBothSubscribers() {
        Subject<String> events = new Subject<>();
        List<String> received = new ArrayList<>();
        events.subscribe(event -> received.add("first " + event));
        events.subscribe(event -> received.add("second " + event));

        events.publish("launch");

        assertThat(received).containsExactly("first launch", "second launch");
    }

    @Test
    void schedulesMailOnlyAfterCommit() {
        SurveyLaunchEmailListener mail = mock(SurveyLaunchEmailListener.class);
        List<Runnable> tasks = new ArrayList<>();
        var config = new ObserverConfig();
        config.register(mock(AuditEventListener.class), mock(SurveyCompletionListener.class), mail, tasks::add);
        var events = config.launchEvents;
        var event = new SurveyLaunchedEvent(UUID.randomUUID(), List.of(UUID.randomUUID()), true);
        events.publish(event);
        assertThat(tasks).isEmpty();

        for (int status : List.of(TransactionSynchronization.STATUS_ROLLED_BACK,
                                  TransactionSynchronization.STATUS_COMMITTED)) {
            TransactionSynchronizationManager.initSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(true);
            try {
                events.publish(event);
                assertThat(tasks).isEmpty();
                for (var callback : TransactionSynchronizationManager.getSynchronizations()) {
                    callback.afterCompletion(status);
                }
            } finally {
                TransactionSynchronizationManager.clear();
            }
        }
        verifyNoInteractions(mail);
        assertThat(tasks).hasSize(1);
        tasks.getFirst().run();
        verify(mail).onSurveyLaunched(event);
    }
}
