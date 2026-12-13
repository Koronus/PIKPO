package com.example.Backend.Directum.notification;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сквозная проверка FR-04: запуск опроса действительно отправляет письмо через SMTP,
 * письмо содержит рабочую ссылку {@code /take/{token}}, а прохождение по ней завершает
 * приглашение. SMTP поднимается встроенным GreenMail — внешний сервер не нужен.
 */
class InvitationEmailIntegrationTest extends ApiIntegrationTestSupport {

    private static final Pattern TAKE_LINK =
            Pattern.compile("(http://localhost:8081/take/[A-Za-z0-9-]+)");

    private static final int SMTP_PORT = freePort();
    private static final GreenMail GREEN_MAIL = startGreenMail();

    @DynamicPropertySource
    static void mailProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> SMTP_PORT);
        registry.add("spring.mail.username", () -> "");
        registry.add("spring.mail.password", () -> "");
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("app.mail.enabled", () -> "true");
        registry.add("app.mail.from", () -> "noreply@directum.local");
        registry.add("app.mail.max-attempts", () -> "1");
        registry.add("app.public-base-url", () -> "http://localhost:8081");
    }

    @BeforeEach
    void clearMailbox() throws Exception {
        GREEN_MAIL.purgeEmailFromAllMailboxes();
    }

    @AfterAll
    static void stopMailServer() {
        GREEN_MAIL.stop();
    }

    @Test
    void sendsInvitationWithWorkingPublicLink() throws Exception {
        String hr = hrToken();

        JsonNode employee = findEmployee(hr, "ivanov@directum.ru");
        String employeeId = employee.get("id").asText();
        String employeeEmail = employee.get("email").asText();

        String title = "Опрос с email " + System.nanoTime();
        String surveyId = createSurvey(hr, title);
        launchSurvey(hr, surveyId, employeeId);

        assertThat(GREEN_MAIL.waitForIncomingEmail(15_000, 1))
                .as("письмо-приглашение должно прийти на SMTP-сервер")
                .isTrue();
        MimeMessage message = Arrays.stream(GREEN_MAIL.getReceivedMessages())
                .filter(mail -> subjectOf(mail).contains(title))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Письмо с темой опроса не найдено"));

        assertThat(subjectOf(message)).contains("Приглашение").contains(title);
        assertThat(recipientsOf(message)).containsExactly(employeeEmail);
        String body = bodyOf(message);
        assertThat(body).contains("Пройти опрос:");

        Matcher matcher = TAKE_LINK.matcher(body);
        assertThat(matcher.find()).as("в письме должна быть абсолютная ссылка на прохождение").isTrue();
        String link = matcher.group(1);
        String token = link.substring(link.lastIndexOf('/') + 1);

        // Ссылка из письма открывает публичную форму именно этого опроса.
        JsonNode publicSurvey = json(mvc.perform(get("/public/surveys/take/" + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(publicSurvey.get("surveyId").asText()).isEqualTo(surveyId);
        assertThat(publicSurvey.get("surveyTitle").asText()).isEqualTo(title);

        // Журнал рассылки и статус приглашения обновляются после успешной отправки.
        JsonNode mailLog = awaitSentMailLog(hr, surveyId);
        assertThat(mailLog.get("status").asText()).isEqualTo("SENT");
        assertThat(mailLog.get("type").asText()).isEqualTo("INVITATION");
        assertThat(mailLog.get("recipientEmail").asText()).isEqualTo(employeeEmail);

        JsonNode invitation = findInvitation(hr, surveyId);
        assertThat(invitation.get("status").asText()).isEqualTo("SENT");

        // Прохождение по ссылке из письма завершает приглашение.
        submitAnswers(token, publicSurvey);
        assertThat(findInvitation(hr, surveyId).get("status").asText()).isEqualTo("COMPLETED");

        mvc.perform(get("/public/surveys/take/" + token))
                .andExpect(status().isForbidden());
    }

    private JsonNode findEmployee(String hr, String email) throws Exception {
        JsonNode employees = json(mvc.perform(get("/employees")
                        .header("Authorization", "Bearer " + hr))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        for (JsonNode employee : employees) {
            if (email.equals(employee.get("email").asText())) {
                return employee;
            }
        }
        throw new AssertionError("Сотрудник " + email + " не найден в seed-данных");
    }

    private String createSurvey(String hr, String title) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("description", "Проверка доставки письма с ссылкой");
        body.put("startDate", Instant.now().minusSeconds(3600).toString());
        body.put("endDate", Instant.now().plusSeconds(30 * 24 * 3600).toString());
        body.put("questions", List.of(
                question("Оцените условия", "SCALE"),
                question("Ваши пожелания", "TEXT")));
        body.put("anonymous", false);
        body.put("is360", false);
        body.put("autoDeleteDays", 30);
        body.put("deleteAfterExport", false);
        body.put("status", "DRAFT");

        String created = mvc.perform(post("/surveys")
                        .header("Authorization", "Bearer " + hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json(created).get("id").asText();
    }

    private Map<String, Object> question(String text, String type) {
        Map<String, Object> question = new LinkedHashMap<>();
        question.put("text", text);
        question.put("type", type);
        question.put("required", true);
        return question;
    }

    private void launchSurvey(String hr, String surveyId, String employeeId) throws Exception {
        String launchBody = objectMapper.writeValueAsString(Map.of(
                "participants", List.of(Map.of("employeeId", employeeId)),
                "sendEmails", true));
        mvc.perform(post("/surveys/" + surveyId + "/launch")
                        .header("Authorization", "Bearer " + hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(launchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailsQueued").value(true));
    }

    private JsonNode awaitSentMailLog(String hr, String surveyId) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        JsonNode last = null;
        while (System.currentTimeMillis() < deadline) {
            last = json(mvc.perform(get("/mail-logs")
                            .param("surveyId", surveyId)
                            .header("Authorization", "Bearer " + hr))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString());
            for (JsonNode entry : last) {
                if ("SENT".equals(entry.get("status").asText())) {
                    return entry;
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Запись MailLog(SENT) не появилась: " + last);
    }

    private JsonNode findInvitation(String hr, String surveyId) throws Exception {
        JsonNode invitations = json(mvc.perform(get("/surveys/" + surveyId + "/invitations")
                        .header("Authorization", "Bearer " + hr))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(invitations.size()).isEqualTo(1);
        return invitations.get(0);
    }

    private void submitAnswers(String token, JsonNode publicSurvey) throws Exception {
        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode question : publicSurvey.get("questions")) {
            Map<String, Object> answer = new LinkedHashMap<>();
            answer.put("questionId", question.get("id").asText());
            answer.put("value", "SCALE".equals(question.get("type").asText())
                    ? "9" : "Ссылка из письма работает");
            answers.add(answer);
        }
        mvc.perform(post("/public/surveys/take/" + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answers))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Ответы сохранены"));
    }

    private static String subjectOf(MimeMessage message) {
        try {
            return message.getSubject() == null ? "" : message.getSubject();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String bodyOf(MimeMessage message) {
        try {
            Object content = message.getContent();
            return content == null ? "" : content.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static List<String> recipientsOf(MimeMessage message) {
        try {
            return Arrays.stream(message.getAllRecipients())
                    .map(Object::toString)
                    .toList();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось выделить порт для GreenMail", ex);
        }
    }

    private static GreenMail startGreenMail() {
        try {
            GreenMail greenMail = new GreenMail(
                    new ServerSetup(SMTP_PORT, "127.0.0.1", ServerSetup.PROTOCOL_SMTP));
            greenMail.start();
            return greenMail;
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось запустить GreenMail", ex);
        }
    }
}
