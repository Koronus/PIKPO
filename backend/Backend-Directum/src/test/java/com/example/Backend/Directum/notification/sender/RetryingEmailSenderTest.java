package com.example.Backend.Directum.notification.sender;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryingEmailSenderTest {

    private final EmailMessage message = new EmailMessage("user@directum.ru", "Тема", "Текст");

    @Test
    void succeedsOnFirstAttempt() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        EmailSender delegate = msg -> attempts.incrementAndGet();

        new RetryingEmailSender(delegate, 3, 0).send(message);

        assertThat(attempts).hasValue(1);
    }

    @Test
    void retriesUntilSuccess() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        EmailSender failingTwice = msg -> {
            if (attempts.incrementAndGet() < 3) {
                throw new IllegalStateException("SMTP unavailable");
            }
        };

        new RetryingEmailSender(failingTwice, 5, 0).send(message);

        assertThat(attempts).hasValue(3);
    }

    @Test
    void rethrowsLastFailureAfterMaxAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        EmailSender alwaysFailing = msg -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("SMTP down");
        };

        assertThatThrownBy(() -> new RetryingEmailSender(alwaysFailing, 2, 0).send(message))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SMTP down");
        assertThat(attempts).hasValue(2);
    }

    @Test
    void treatsZeroAttemptsAsSingleAttempt() {
        AtomicInteger attempts = new AtomicInteger();
        EmailSender alwaysFailing = msg -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("fail");
        };

        assertThatThrownBy(() -> new RetryingEmailSender(alwaysFailing, 0, 0).send(message))
                .isInstanceOf(IllegalStateException.class);
        assertThat(attempts).hasValue(1);
    }
}
