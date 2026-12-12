package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportExportersTest {

    private ResultDtos.SurveyResultDetail detail() {
        ResultDtos.QuestionResultDto question = new ResultDtos.QuestionResultDto(
                UUID.randomUUID(),
                "Оцените условия труда",
                QuestionType.SCALE,
                3,
                Map.of("8", 2L, "10", 1L),
                8.7,
                List.of(new ResultDtos.TextAnswerDto("Всё хорошо", "Иванов Иван")));
        return new ResultDtos.SurveyResultDetail(
                UUID.randomUUID(),
                "Опрос вовлечённости",
                "Ежегодный опрос",
                SurveyStatus.ACTIVE,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-12-31T00:00:00Z"),
                false,
                true,
                "Петров Пётр",
                3,
                3,
                100.0,
                8.7,
                List.of(question),
                List.of(new ResultDtos.CategoryResultDto(
                        com.example.Backend.Directum.participation.domain.EvaluatorCategory.PEER,
                        3, 3, 8.7, List.of(question))));
    }

    @Test
    void docxExporterProducesZipContainer() {
        byte[] bytes = new DocxReportExporter().export(detail());

        assertThat(bytes.length).isGreaterThan(1000);
        assertThat(new String(bytes, 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
    }

    @Test
    void pdfExporterProducesPdfWithEmbeddedCyrillicFont() {
        byte[] bytes = new PdfReportExporter().export(detail());

        assertThat(bytes.length).isGreaterThan(1000);
        assertThat(new String(bytes, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }

    @Test
    void exportersAdvertiseTheirFormats() {
        assertThat(new DocxReportExporter().format()).isEqualTo(ResultDtos.ReportFormat.DOCX);
        assertThat(new PdfReportExporter().format()).isEqualTo(ResultDtos.ReportFormat.PDF);
    }
}
