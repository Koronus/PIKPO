package com.example.Backend.Directum.participation.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicSurveyApiIntegrationTest extends ApiIntegrationTestSupport {

    /**
     * Каждый тест создаёт собственный опрос и приглашение, чтобы не зависеть
     * от порядка выполнения и от демо-данных (они могут быть израсходованы
     * другим тестом).
     */
    private JsonNode createLaunchedInvitation() throws Exception {
        String token = hrToken();
        String surveys = mvc.perform(get("/surveys").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode surveyList = json(surveys);
        assertThat(surveyList.size()).isGreaterThan(0);

        String employees = mvc.perform(get("/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode employeeList = json(employees);
        assertThat(employeeList.size()).isGreaterThan(0);
        String employeeId = employeeList.get(0).get("id").asText();

        String start = Instant.now().minusSeconds(3600).toString();
        String end = Instant.now().plusSeconds(30 * 24 * 3600).toString();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Публичный опрос " + System.nanoTime());
        body.put("description", "Проверка публичного прохождения");
        body.put("startDate", start);
        body.put("endDate", end);
        body.put("questions", List.of(
                question("Оцените условия", "SCALE", null, true),
                question("Ваши пожелания", "TEXT", null, false),
                question("Выберите вариант", "SINGLE_CHOICE", List.of("Да", "Нет"), true),
                question("Выберите несколько", "MULTIPLE_CHOICE", List.of("Спорт", "Чтение"), true),
                question("Рекомендуете компанию?", "YES_NO", null, true)));
        body.put("anonymous", false);
        body.put("is360", false);
        body.put("autoDeleteDays", 30);
        body.put("deleteAfterExport", false);
        body.put("status", "DRAFT");

        String created = mvc.perform(post("/surveys")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String surveyId = json(created).get("id").asText();

        String launchBody = objectMapper.writeValueAsString(Map.of(
                "participants", List.of(Map.of("employeeId", employeeId, "category", "PEER")),
                "sendEmails", false));
        mvc.perform(post("/surveys/" + surveyId + "/launch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(launchBody))
                .andExpect(status().isOk());

        String invitationsJson = mvc.perform(get("/surveys/" + surveyId + "/invitations")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode invitations = json(invitationsJson);
        assertThat(invitations.size()).isEqualTo(1);
        return invitations.get(0);
    }

    private Map<String, Object> question(String text, String type, List<String> options, boolean required) {
        Map<String, Object> question = new LinkedHashMap<>();
        question.put("text", text);
        question.put("type", type);
        if (options != null) {
            question.put("options", options);
        }
        question.put("required", required);
        return question;
    }

    private String answerValue(String type, JsonNode options) {
        return switch (type) {
            case "MULTIPLE_CHOICE" -> null;
            case "SCALE" -> "8";
            case "TEXT" -> "Ответ интеграционного теста";
            default -> options != null && options.size() > 0 ? options.get(0).asText() : "Да";
        };
    }

    @Test
    void resolvesPublicSurveyByToken() throws Exception {
        JsonNode invitation = createLaunchedInvitation();
        String token = invitation.get("token").asText();

        mvc.perform(get("/public/surveys/take/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.surveyTitle").isNotEmpty())
                .andExpect(jsonPath("$.participantName").isNotEmpty())
                .andExpect(jsonPath("$.questions").isArray())
                .andExpect(jsonPath("$.questions[0].id").isNotEmpty());
    }

    @Test
    void rejectsUnknownToken() throws Exception {
        mvc.perform(get("/public/surveys/take/unknown-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesRequiredAnswers() throws Exception {
        JsonNode invitation = createLaunchedInvitation();
        String token = invitation.get("token").asText();

        mvc.perform(post("/public/surveys/take/" + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void submitsAnswersAndBlocksSecondAttempt() throws Exception {
        JsonNode invitation = createLaunchedInvitation();
        String token = invitation.get("token").asText();

        String surveyJson = mvc.perform(get("/public/surveys/take/" + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode survey = json(surveyJson);
        assertThat(survey.get("questions").size()).isGreaterThan(0);

        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode question : survey.get("questions")) {
            String type = question.get("type").asText();
            JsonNode options = question.get("options");
            Map<String, Object> answer = new LinkedHashMap<>();
            answer.put("questionId", question.get("id").asText());
            if ("MULTIPLE_CHOICE".equals(type)) {
                answer.put("values", List.of(options.get(0).asText()));
            } else {
                answer.put("value", answerValue(type, options));
            }
            answers.add(answer);
        }

        mvc.perform(post("/public/surveys/take/" + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Ответы сохранены"));

        String surveyId = survey.get("surveyId").asText();
        String invitationsJson = mvc.perform(get("/surveys/" + surveyId + "/invitations")
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode stored = null;
        for (JsonNode candidate : json(invitationsJson)) {
            if (candidate.get("id").asText().equals(invitation.get("id").asText())) {
                stored = candidate;
                break;
            }
        }
        assertThat(stored).isNotNull();
        assertThat(stored.get("status").asText()).isEqualTo("COMPLETED");

        mvc.perform(get("/public/surveys/take/" + token))
                .andExpect(status().isForbidden());

        mvc.perform(post("/public/surveys/take/" + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isForbidden());
    }
}
