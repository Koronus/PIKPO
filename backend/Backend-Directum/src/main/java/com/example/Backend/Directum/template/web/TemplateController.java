package com.example.Backend.Directum.template.web;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.template.service.TemplateService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/templates")
public class TemplateController {

    private final TemplateService templateService;

    public TemplateController(TemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public List<TemplateDtos.TemplateDto> list(
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        return templateService.list(includeArchived);
    }

    @GetMapping("/{id}")
    public TemplateDtos.TemplateDto get(@PathVariable UUID id) {
        return templateService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('HR')")
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateDtos.TemplateDto create(@Valid @RequestBody TemplateDtos.TemplateRequest request,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        return templateService.create(request, user.id());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('HR')")
    public TemplateDtos.TemplateDto update(@PathVariable UUID id,
                                           @Valid @RequestBody TemplateDtos.TemplateRequest request) {
        return templateService.update(id, request);
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasRole('HR')")
    public TemplateDtos.ArchiveResponse archive(@PathVariable UUID id) {
        return templateService.archive(id);
    }
}
