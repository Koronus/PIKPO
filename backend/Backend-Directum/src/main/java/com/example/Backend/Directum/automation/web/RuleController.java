package com.example.Backend.Directum.automation.web;

import com.example.Backend.Directum.automation.service.AutomationService;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/rules")
@PreAuthorize("hasRole('HR')")
public class RuleController {

    private final AutomationService automationService;

    public RuleController(AutomationService automationService) {
        this.automationService = automationService;
    }

    @GetMapping
    public List<AutomationDtos.RuleDto> list() {
        return automationService.rules();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AutomationDtos.RuleDto create(@Valid @RequestBody AutomationDtos.RuleRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return automationService.createRule(request, user);
    }

    @PutMapping("/{id}")
    public AutomationDtos.RuleDto update(@PathVariable UUID id,
                                         @Valid @RequestBody AutomationDtos.RuleRequest request) {
        return automationService.updateRule(id, request);
    }

    @PostMapping("/{id}/disable")
    public AutomationDtos.RuleDto disable(@PathVariable UUID id) {
        return automationService.disableRule(id);
    }
}
