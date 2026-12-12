package com.example.Backend.Directum.notification.config;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.notification.sender.EmailSender;
import com.example.Backend.Directum.notification.sender.LoggingEmailSender;
import com.example.Backend.Directum.notification.sender.RetryingEmailSender;
import com.example.Backend.Directum.notification.sender.SmtpEmailSender;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
public class EmailConfig {

    @Bean
    public EmailSender emailSender(JavaMailSender mailSender, AppProperties properties) {
        EmailSender base = properties.getMail().isEnabled()
                ? new SmtpEmailSender(mailSender, properties.getMail().getFrom())
                : new LoggingEmailSender();
        return new RetryingEmailSender(base,
                properties.getMail().getMaxAttempts(),
                properties.getMail().getRetryDelayMs());
    }
}
