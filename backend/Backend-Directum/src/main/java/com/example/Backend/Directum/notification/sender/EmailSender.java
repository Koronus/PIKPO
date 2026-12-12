package com.example.Backend.Directum.notification.sender;

/**
 * Порт отправки письма. Позволяет подменить SMTP на логирование в dev
 * и обернуть реализацию декоратором Retry.
 */
public interface EmailSender {

    void send(EmailMessage message) throws Exception;
}
