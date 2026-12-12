package com.example.Backend.Directum.automation.web;

import com.example.Backend.Directum.automation.service.AutomationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/events")
@PreAuthorize("hasRole('HR')")
public class EventLogController {

    private final AutomationService automationService;

    public EventLogController(AutomationService automationService) {
        this.automationService = automationService;
    }

    @GetMapping
    public List<AutomationDtos.EventLogDto> list() {
        return automationService.eventLogs();
    }
}
