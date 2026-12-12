package com.example.Backend.Directum.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decorator: добавляет Retry policy к любой реализации EmailSender (NFR-03).
 * Ошибки SMTP не теряются: после исчерпания попыток исключение уходит в EmailService,
 * где фиксируется статус FAILED и возможность повторной отправки.
 */
public class RetryingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(RetryingEmailSender.class);

    private final EmailSender delegate;
    private final int maxAttempts;
    private final long delayMs;

    public RetryingEmailSender(EmailSender delegate, int maxAttempts, long delayMs) {
        this.delegate = delegate;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.delayMs = Math.max(0, delayMs);
    }

    @Override
    public void send(EmailMessage message) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                delegate.send(message);
                return;
            } catch (Exception ex) {
                last = ex;
                log.warn("Email send attempt {}/{} failed: {}", attempt, maxAttempts, ex.getClass().getSimpleName());
                if (attempt < maxAttempts && delayMs > 0) {
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw interrupted;
                    }
                }
            }
        }
        throw last == null ? new IllegalStateException("Email send failed") : last;
    }
}
