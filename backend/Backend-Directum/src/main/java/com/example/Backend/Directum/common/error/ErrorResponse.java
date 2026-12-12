package com.example.Backend.Directum.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(
        String message,
        String code,
        Map<String, String> details,
        Instant timestamp
) {
    public static ErrorResponse of(String message, String code) {
        return new ErrorResponse(message, code, Map.of(), Instant.now());
    }

    public static ErrorResponse of(String message, String code, Map<String, String> details) {
        return new ErrorResponse(message, code, details, Instant.now());
    }
}
