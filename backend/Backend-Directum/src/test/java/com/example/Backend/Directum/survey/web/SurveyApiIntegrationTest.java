package com.example.Backend.Directum.survey.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SurveyApiIntegrationTest extends ApiIntegrationTestSupport {

    private String createSurvey(String token, String title) throws Exception {
        String start = Instant.now().minusSeconds(3600).toString();
        String end = Instant.now().plusSeconds(30 * 24 * 3600).toString();
        String body = objectMapper.writeValueAsString(Map.of(
                "title", title,
                "description", "Интеграционный тест",
                "startDate", start,
                "endDate", end,
                "questions", java.util.List.of(
                        Map.of("text", "Оцените условия", "type", "SCALE", "required", true),
                        Map.of("text", "Ваши пожелания", "type", "TEXT", "required", false)),
                "anonymous", false,
                "is360", false,
                "autoDeleteDays", 30,
                "deleteAfterExport", false,
                "status", "DRAFT"));
        String response = mvc.perform(post("/surveys")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.questionsCount").value(2))
                .andReturn().getResponse().getContentAsString();
        return json(response).get("id").asText();
    }

    @Test
    void hrSeesSurveyList() throws Exception {
        mvc.perform(get("/surveys").header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].title").isNotEmpty());
    }

    @Test
    void employeeCreatesAndLaunchesOnlyOwnSurvey() throws Exception {
        String token = employeeToken();
        String auth = "Bearer " + token;
        String own = createSurvey(token, "Опрос сотрудника " + System.nanoTime());
        String other = createSurvey(hrToken(), "Чужой опрос " + System.nanoTime());
        mvc.perform(get("/surveys").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(own)))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(other))));
        String options = mvc.perform(get("/employees/participants").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").isNotEmpty())
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String body = objectMapper.writeValueAsString(Map.of("sendEmails", false,
                "participants", java.util.List.of(Map.of("employeeId", json(options).get(0).get("id").asText()))));
        mvc.perform(post("/surveys/" + other + "/launch").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/surveys/" + own + "/launch").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/surveys/" + own + "/launch").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitationsGenerated").value(1));
        mvc.perform(delete("/surveys/" + own).header("Authorization", auth))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeeSeesOnlyOwnSurveys() throws Exception {
        mvc.perform(get("/surveys").header("Authorization", "Bearer " + employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void rejectsSurveyWithoutTitle() throws Exception {
        // Все поля, кроме title, заполнены, чтобы проверить именно bean validation,
        // а не ошибку десериализации неполного JSON.
        String body = "{\"description\":\"Без названия\","
                + "\"startDate\":\"2026-01-01T00:00:00Z\","
                + "\"endDate\":\"2027-01-01T00:00:00Z\","
                + "\"questions\":[],"
                + "\"anonymous\":false,"
                + "\"is360\":false,"
                + "\"autoDeleteDays\":30,"
                + "\"deleteAfterExport\":false,"
                + "\"status\":\"DRAFT\"}";
        mvc.perform(post("/surveys")
                        .header("Authorization", "Bearer " + hrToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void createsAndLaunchesSurveyForParticipant() throws Exception {
        String token = hrToken();
        String surveyId = createSurvey(token, "Интеграционный опрос запуска " + System.nanoTime());

        String employees = mvc.perform(get("/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode employeeList = json(employees);
        assertThat(employeeList.size()).isGreaterThan(0);
        String employeeId = employeeList.get(0).get("id").asText();

        String launchBody = objectMapper.writeValueAsString(Map.of(
                "participants", java.util.List.of(Map.of("employeeId", employeeId, "category", "PEER")),
                "sendEmails", false));
        mvc.perform(post("/surveys/" + surveyId + "/launch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(launchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.invitationsGenerated").value(1));

        mvc.perform(get("/surveys/" + surveyId + "/invitations")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].employeeId").value(employeeId))
                .andExpect(jsonPath("$[0].token").isNotEmpty());
    }

    @Test
    void managerCannotDeleteSurvey() throws Exception {
        String surveyId = createSurvey(hrToken(), "Опрос для проверки удаления " + System.nanoTime());

        mvc.perform(delete("/surveys/" + surveyId)
                        .header("Authorization", "Bearer " + managerToken()))
                .andExpect(status().isForbidden());
    }
}
