package com.example.Backend.Directum.participation.web;

import com.example.Backend.Directum.participation.service.PublicSurveyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Публичные эндпоинты прохождения опроса по уникальной ссылке (FR-01).
 * JWT не требуется; доступ определяется криптостойким токеном приглашения.
 */
@RestController
@RequestMapping("/public/surveys")
public class PublicSurveyController {

    private final PublicSurveyService publicSurveyService;

    public PublicSurveyController(PublicSurveyService publicSurveyService) {
        this.publicSurveyService = publicSurveyService;
    }

    @GetMapping("/take/{token}")
    public PublicSurveyDtos.PublicSurveyDto get(@PathVariable String token) {
        return publicSurveyService.get(token);
    }

    @PostMapping("/take/{token}")
    public PublicSurveyDtos.SubmitResponse submit(@PathVariable String token,
                                                  @Valid @RequestBody PublicSurveyDtos.SubmitAnswersRequest request) {
        return publicSurveyService.submit(token, request);
    }
}
