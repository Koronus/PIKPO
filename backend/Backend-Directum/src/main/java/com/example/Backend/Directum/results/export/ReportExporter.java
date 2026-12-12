package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.results.web.ResultDtos;

/**
 * Порт формирования файла отчёта (FR-10). Новый формат добавляется
 * новой реализацией, не изменяя сервис экспорта (Open/Closed).
 */
public interface ReportExporter {

    ResultDtos.ReportFormat format();

    byte[] export(ResultDtos.SurveyResultDetail detail);
}
