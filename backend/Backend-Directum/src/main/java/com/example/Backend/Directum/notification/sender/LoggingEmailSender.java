package com.example.Backend.Directum.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dev-реализация: письма не уходят, но факт отправки виден в логе.
 * Используется, когда SMTP не настроен (APP_MAIL_ENABLED=false).
 */
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(EmailMessage message) {
        // NFR-01: не логируем текст письма и полный email.
        log.info("DEV email: subject={}, recipient={}", message.subject(), mask(message.to()));
    }

    private String mask(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String visible = name.length() <= 2 ? "*" : name.substring(0, 2) + "***";
        return visible + email.substring(at);
    }
}
