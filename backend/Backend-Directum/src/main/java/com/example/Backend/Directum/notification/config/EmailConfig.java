package com.example.Backend.Directum.notification.config;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.notification.sender.EmailSender;
import com.example.Backend.Directum.notification.sender.LoggingEmailSender;
import com.example.Backend.Directum.notification.sender.RetryingEmailSender;
import com.example.Backend.Directum.notification.sender.SmtpEmailSender;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Сборка цепочки EmailSender: выбор транспорта и обёртка retry-декоратором.
 * Обычный класс без Spring-аннотаций — вызывается явно из {@code EmailService}.
 */
public final class EmailConfig {

    private EmailConfig() {
    }

    public static EmailSender create(JavaMailSender mailSender, AppProperties properties) {
        EmailSender base = properties.getMail().isEnabled()
                ? new SmtpEmailSender(mailSender, properties.getMail().getFrom())
                : new LoggingEmailSender();
        return new RetryingEmailSender(base,
                properties.getMail().getMaxAttempts(),
                properties.getMail().getRetryDelayMs());
    }
}
