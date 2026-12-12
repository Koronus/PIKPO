package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.results.web.ResultDtos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportExporterFactoryTest {

    private final ReportExporter docx = new ReportExporter() {
        @Override
        public ResultDtos.ReportFormat format() {
            return ResultDtos.ReportFormat.DOCX;
        }

        @Override
        public byte[] export(ResultDtos.SurveyResultDetail detail) {
            return new byte[]{1};
        }
    };

    private final ReportExporter pdf = new ReportExporter() {
        @Override
        public ResultDtos.ReportFormat format() {
            return ResultDtos.ReportFormat.PDF;
        }

        @Override
        public byte[] export(ResultDtos.SurveyResultDetail detail) {
            return new byte[]{2};
        }
    };

    @Test
    void returnsExporterForEachRegisteredFormat() {
        ReportExporterFactory factory = new ReportExporterFactory(List.of(docx, pdf));

        assertThat(factory.get(ResultDtos.ReportFormat.DOCX)).isSameAs(docx);
        assertThat(factory.get(ResultDtos.ReportFormat.PDF)).isSameAs(pdf);
    }

    @Test
    void rejectsUnknownFormat() {
        ReportExporterFactory factory = new ReportExporterFactory(List.of(docx));

        assertThatThrownBy(() -> factory.get(ResultDtos.ReportFormat.PDF))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("PDF");
    }
}
