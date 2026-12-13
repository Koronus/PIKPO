package com.example.Backend.Directum.automation.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * FR-06 (правила автосоздания) и FR-07 (webhook от внешней HR-системы).
 */
class AutomationApiIntegrationTest extends ApiIntegrationTestSupport {

    private static final String WEBHOOK_TOKEN = "demo-webhook-token";

    private String firstTemplateId() throws Exception {
        String response = mvc.perform(get("/templates").header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode templates = json(response);
        assertThat(templates).isNotEmpty();
        return templates.get(0).get("id").asText();
    }

    private String createRule(String name, String eventType) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", name,
                "eventType", eventType,
                "templateId", firstTemplateId(),
                "targetRole", "SELF",
                "offsetDays", 0,
                "active", true
        ));
        mvc.perform(post("/rules")
                        .header("Authorization", "Bearer " + hrToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.active").value(true));
        return name;
    }

    @Test
    void hrCreatesRuleAndSeesItInList() throws Exception {
        String name = "Правило аттестации " + System.nanoTime();
        createRule(name, "CERTIFICATION_PASSED");

        mvc.perform(get("/rules").header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '" + name + "')]").exists());
    }

    @Test
    void webhookCreatesSurveyForEmployeeByEmail() throws Exception {
        String name = "Правило наставника " + System.nanoTime();
        createRule(name, "MENTOR_FEEDBACK");

        String body = objectMapper.writeValueAsString(Map.of(
                "eventType", "MENTOR_FEEDBACK",
                "employeeId", "ivanov@directum.ru"
        ));
        mvc.perform(post("/webhooks/hr-system")
                        .header("X-Webhook-Token", WEBHOOK_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.createdSurveys").value(1));

        String surveys = mvc.perform(get("/surveys").header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode list = json(surveys);
        boolean created = false;
        for (JsonNode survey : list) {
            if (survey.get("title").asText().startsWith(name)) {
                created = true;
                assertThat(survey.get("status").asText()).isEqualTo("ACTIVE");
            }
        }
        assertThat(created).as("опрос, созданный по правилу webhook").isTrue();
    }

    @Test
    void webhookRejectsInvalidToken() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "eventType", "CERTIFICATION_PASSED",
                "employeeId", "ivanov@directum.ru"
        ));
        mvc.perform(post("/webhooks/hr-system")
                        .header("X-Webhook-Token", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }
}
