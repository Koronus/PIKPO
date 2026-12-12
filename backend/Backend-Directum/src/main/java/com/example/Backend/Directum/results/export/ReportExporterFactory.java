package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.results.web.ResultDtos;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Factory Method для экспортёров (FR-10).
 * Сервис экспорта запрашивает готовый экспортёр по формату и не знает,
 * какой класс за ним стоит — добавление нового формата не меняет вызывающий код.
 */
@Service
public class ReportExporterFactory {

    private final Map<ResultDtos.ReportFormat, ReportExporter> exporters =
            new EnumMap<>(ResultDtos.ReportFormat.class);

    public ReportExporterFactory(List<ReportExporter> exporters) {
        for (ReportExporter exporter : exporters) {
            this.exporters.put(exporter.format(), exporter);
        }
    }

    public ReportExporter get(ResultDtos.ReportFormat format) {
        ReportExporter exporter = exporters.get(format);
        if (exporter == null) {
            throw ApiException.badRequest("Неподдерживаемый формат отчёта: " + format);
        }
        return exporter;
    }
}
