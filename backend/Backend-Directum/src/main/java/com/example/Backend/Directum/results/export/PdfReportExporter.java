package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.results.web.ResultDtos;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * PDF-отчёт (FR-10 AC-1). Для кириллицы подключается TTF из classpath,
 * при его отсутствии используется встроенный шрифт с кодировкой Cp1251.
 */
@Component
public class PdfReportExporter implements ReportExporter {

    private static final String FONT_RESOURCE = "/fonts/NotoSans-Regular.ttf";

    @Override
    public ResultDtos.ReportFormat format() {
        return ResultDtos.ReportFormat.PDF;
    }

    @Override
    public byte[] export(ResultDtos.SurveyResultDetail detail) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            Font titleFont = font(18, Font.BOLD);
            Font headingFont = font(13, Font.BOLD);
            Font bodyFont = font(10, Font.NORMAL);

            document.add(new Paragraph("Отчёт по опросу: " + detail.title(), titleFont));
            document.add(new Paragraph(" ", bodyFont));
            document.add(new Paragraph("Период: " + detail.startDate() + " — " + detail.endDate(), bodyFont));
            document.add(new Paragraph("Приглашено: " + detail.invited()
                    + "; завершили: " + detail.completed()
                    + "; доля завершения: " + detail.completionRate() + "%", bodyFont));
            if (detail.averageRating() != null) {
                document.add(new Paragraph("Средняя оценка: " + detail.averageRating(), bodyFont));
            }
            if (detail.is360()) {
                document.add(new Paragraph("Тип: оценка 360"
                        + (detail.targetEmployeeName() == null ? "" : ", оцениваемый: " + detail.targetEmployeeName()), bodyFont));
                document.add(new Paragraph("Данные по категориям оценщиков агрегированы и анонимизированы.", bodyFont));
                for (ResultDtos.CategoryResultDto category : detail.categories()) {
                    document.add(new Paragraph("Категория: " + category.category(), headingFont));
                    document.add(new Paragraph("Приглашено: " + category.invited()
                            + "; завершили: " + category.completed()
                            + (category.average() == null ? "" : "; средняя: " + category.average()), bodyFont));
                    appendQuestions(document, category.questions(), headingFont, bodyFont);
                }
            } else {
                appendQuestions(document, detail.questions(), headingFont, bodyFont);
            }
            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            if (document.isOpen()) {
                document.close();
            }
            throw new IllegalStateException("Не удалось сформировать PDF", ex);
        }
    }

    private void appendQuestions(Document document,
                                 java.util.List<ResultDtos.QuestionResultDto> questions,
                                 Font headingFont,
                                 Font bodyFont) {
        int index = 1;
        for (ResultDtos.QuestionResultDto question : questions) {
            document.add(new Paragraph(index++ + ". " + question.text(), headingFont));
            document.add(new Paragraph("Ответов: " + question.answersCount()
                    + (question.average() == null ? "" : "; средняя оценка: " + question.average()), bodyFont));
            question.distribution().forEach((option, count) ->
                    addQuietly(document, new Paragraph("  • " + option + ": " + count, bodyFont)));
            for (ResultDtos.TextAnswerDto answer : question.textAnswers()) {
                String author = answer.respondentName() == null ? "" : " (" + answer.respondentName() + ")";
                addQuietly(document, new Paragraph("  — " + answer.value() + author, bodyFont));
            }
        }
    }

    private void addQuietly(Document document, Paragraph paragraph) {
        try {
            document.add(paragraph);
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось добавить абзац в PDF", ex);
        }
    }

    private Font font(int size, int style) throws Exception {
        BaseFont baseFont = loadBaseFont();
        return new Font(baseFont, size, style);
    }

    private BaseFont loadBaseFont() throws Exception {
        try (InputStream stream = PdfReportExporter.class.getResourceAsStream(FONT_RESOURCE)) {
            if (stream != null) {
                byte[] bytes = stream.readAllBytes();
                return BaseFont.createFont("NotoSans-Regular.ttf", BaseFont.IDENTITY_H,
                        BaseFont.EMBEDDED, true, bytes, null);
            }
        }
        return BaseFont.createFont(BaseFont.HELVETICA, "Cp1251", BaseFont.NOT_EMBEDDED);
    }
}
