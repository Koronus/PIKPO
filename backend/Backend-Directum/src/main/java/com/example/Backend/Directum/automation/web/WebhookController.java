package com.example.Backend.Directum.automation.web;

import com.example.Backend.Directum.automation.service.AutomationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Внешний webhook HR-системы (FR-07). Аутентификация — секретный токен из env.
 */
@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private final AutomationService automationService;

    public WebhookController(AutomationService automationService) {
        this.automationService = automationService;
    }

    @PostMapping("/hr-system")
    public AutomationDtos.WebhookResponse handle(
            @RequestHeader(value = "X-Webhook-Token", required = false) String token,
            @Valid @RequestBody AutomationDtos.WebhookRequest request) {
        return automationService.handleWebhook(token, request);
    }
}
