package com.example.Backend.Directum;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiIntegrationTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected String tokenFor(String email, String password) throws Exception {
        String response = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("email", email, "password", password))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
    }

    protected String hrToken() throws Exception {
        return tokenFor("hr@directum.ru", "Password123!");
    }

    protected String managerToken() throws Exception {
        return tokenFor("manager@directum.ru", "Password123!");
    }

    protected String employeeToken() throws Exception {
        return tokenFor("ivanov@directum.ru", "Password123!");
    }

    protected JsonNode json(String content) {
        return objectMapper.readTree(content);
    }
}
