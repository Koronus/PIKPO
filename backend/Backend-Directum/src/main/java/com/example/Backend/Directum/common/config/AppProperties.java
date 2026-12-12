package com.example.Backend.Directum.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Внешняя конфигурация приложения. Секреты приходят из переменных окружения (NFR-01).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String publicBaseUrl = "http://localhost:5173";
    private Security security = new Security();
    private Mail mail = new Mail();
    private Webhook webhook = new Webhook();
    private Retention retention = new Retention();
    private Reminder reminder = new Reminder();
    private Seed seed = new Seed();

    @Getter
    @Setter
    public static class Security {
        private String jwtSecret = "development-only-secret-key-change-in-production-0123456789";
        private long accessTokenMinutes = 480;
    }

    @Getter
    @Setter
    public static class Mail {
        private boolean enabled = false;
        private String from = "noreply@directum.local";
        private int maxAttempts = 3;
        private long retryDelayMs = 200;
    }

    @Getter
    @Setter
    public static class Webhook {
        private String token = "demo-webhook-token";
    }

    @Getter
    @Setter
    public static class Retention {
        private int defaultDays = 30;
    }

    @Getter
    @Setter
    public static class Reminder {
        private int daysBeforeEnd = 2;
    }

    @Getter
    @Setter
    public static class Seed {
        private boolean enabled = true;
    }
}
