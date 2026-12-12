package com.example.Backend.Directum.common.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health-check (NFR-03): используется системами мониторинга и Docker healthcheck.
 */
@RestController
public class HealthController {

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("service", "Backend-Directum");
        result.put("timestamp", Instant.now());
        try (Connection connection = dataSource.getConnection()) {
            result.put("database", connection.isValid(2) ? "UP" : "DOWN");
        } catch (Exception ex) {
            result.put("status", "DEGRADED");
            result.put("database", "DOWN");
        }
        return result;
    }
}
