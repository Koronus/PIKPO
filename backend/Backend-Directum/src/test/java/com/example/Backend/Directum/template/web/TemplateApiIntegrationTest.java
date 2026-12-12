package com.example.Backend.Directum.template.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TemplateApiIntegrationTest extends ApiIntegrationTestSupport {

    @Test
    void hrCreatesTemplateWithQuestions() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "title", "Шаблон интеграционного теста " + System.nanoTime(),
                "description", "Проверка создания",
                "questions", List.of(
                        Map.of("text", "Оцените адаптацию", "type", "SCALE", "required", true),
                        Map.of("text", "Что улучшить", "type", "TEXT", "required", false))));

        String response = mvc.perform(post("/templates")
                        .header("Authorization", "Bearer " + hrToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.questionsCount").value(2))
                .andReturn().getResponse().getContentAsString();

        JsonNode template = json(response);
        String templateId = template.get("id").asText();
        assertThat(template.get("questions")).hasSize(2);

        mvc.perform(post("/templates/" + templateId + "/archive")
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void managerCannotCreateTemplate() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "title", "Запрещённый шаблон",
                "description", "Не должен создаться",
                "questions", List.of(Map.of("text", "Вопрос", "type", "TEXT", "required", true))));

        mvc.perform(post("/templates")
                        .header("Authorization", "Bearer " + managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void listsTemplates() throws Exception {
        mvc.perform(get("/templates").header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].title").isNotEmpty());
    }
}
