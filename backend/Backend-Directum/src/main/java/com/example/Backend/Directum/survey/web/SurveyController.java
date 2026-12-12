package com.example.Backend.Directum.survey.web;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.service.SurveyLaunchService;
import com.example.Backend.Directum.survey.service.SurveyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/surveys")
public class SurveyController {

    private final SurveyService surveyService;
    private final SurveyLaunchService launchService;

    public SurveyController(SurveyService surveyService,
                            SurveyLaunchService launchService) {
        this.surveyService = surveyService;
        this.launchService = launchService;
    }

    @GetMapping
    public List<SurveyDtos.SurveyDto> list(@AuthenticationPrincipal AuthenticatedUser user,
                                           @RequestParam(required = false) String search) {
        return surveyService.list(user, search);
    }

    @GetMapping("/{id}")
    public SurveyDtos.SurveyDto get(@PathVariable UUID id,
                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return surveyService.get(id, user);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    public SurveyDtos.SurveyDto create(@Valid @RequestBody SurveyDtos.CreateSurveyRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser user) {
        return surveyService.create(request, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    public SurveyDtos.SurveyDto update(@PathVariable UUID id,
                                       @Valid @RequestBody SurveyDtos.UpdateSurveyRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser user) {
        return surveyService.update(id, request, user);
    }

    @PostMapping("/{id}/launch")
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    public SurveyDtos.LaunchResponse launch(@PathVariable UUID id,
                                            @RequestBody(required = false) SurveyDtos.LaunchRequest request,
                                            @AuthenticationPrincipal AuthenticatedUser user) {
        return launchService.launch(id, request, user);
    }

    @GetMapping("/{id}/stats")
    public SurveyDtos.SurveyStatsDto stats(@PathVariable UUID id,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        return surveyService.stats(id, user);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('HR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id,
                       @AuthenticationPrincipal AuthenticatedUser user) {
        surveyService.delete(id, user);
    }
}
