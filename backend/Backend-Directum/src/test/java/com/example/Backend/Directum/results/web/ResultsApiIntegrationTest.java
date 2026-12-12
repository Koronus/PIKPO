package com.example.Backend.Directum.results.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ResultsApiIntegrationTest extends ApiIntegrationTestSupport {

    private String firstResultSurveyId(String token) throws Exception {
        String body = mvc.perform(get("/results").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andReturn().getResponse().getContentAsString();
        JsonNode list = json(body);
        assertThat(list.size()).isGreaterThan(0);
        return list.get(0).get("surveyId").asText();
    }

    @Test
    void hrReadsAggregatedResults() throws Exception {
        String token = hrToken();
        String surveyId = firstResultSurveyId(token);

        mvc.perform(get("/results/" + surveyId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.invited").isNumber())
                .andExpect(jsonPath("$.questions").isArray())
                .andExpect(jsonPath("$.questions[0].answersCount").isNumber());
    }

    @Test
    void managerReadsScopedResults() throws Exception {
        mvc.perform(get("/results").header("Authorization", "Bearer " + managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void employeeCannotReadResults() throws Exception {
        mvc.perform(get("/results").header("Authorization", "Bearer " + employeeToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void exportsPdfReport() throws Exception {
        String token = hrToken();
        String surveyId = firstResultSurveyId(token);

        MvcResult result = mvc.perform(get("/results/" + surveyId + "/export?format=PDF")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(1000);
        assertThat(new String(bytes, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }

    @Test
    void exportsDocxReport() throws Exception {
        String token = hrToken();
        String surveyId = firstResultSurveyId(token);

        MvcResult result = mvc.perform(get("/results/" + surveyId + "/export?format=DOCX")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(1000);
        assertThat(new String(bytes, 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
    }
}
