package com.example.Backend.Directum.results.export;

import com.example.Backend.Directum.results.web.ResultDtos;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;

/**
 * DOCX-отчёт (FR-10 AC-1).
 */
@Component
public class DocxReportExporter implements ReportExporter {

    @Override
    public ResultDtos.ReportFormat format() {
        return ResultDtos.ReportFormat.DOCX;
    }

    @Override
    public byte[] export(ResultDtos.SurveyResultDetail detail) {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            heading(document, "Отчёт по опросу: " + detail.title(), 18);
            paragraph(document, "Период: " + detail.startDate() + " — " + detail.endDate(), false);
            paragraph(document, "Приглашено: " + detail.invited()
                    + "; завершили: " + detail.completed()
                    + "; доля завершения: " + detail.completionRate() + "%", false);
            if (detail.averageRating() != null) {
                paragraph(document, "Средняя оценка: " + detail.averageRating(), false);
            }
            if (detail.is360()) {
                paragraph(document, "Тип: оценка 360"
                        + (detail.targetEmployeeName() == null ? "" : ", оцениваемый: " + detail.targetEmployeeName()), false);
                paragraph(document, "Данные по категориям оценщиков агрегированы и анонимизированы.", false);
                for (ResultDtos.CategoryResultDto category : detail.categories()) {
                    heading(document, "Категория: " + categoryLabel(category), 14);
                    paragraph(document, "Приглашено: " + category.invited()
                            + "; завершили: " + category.completed()
                            + (category.average() == null ? "" : "; средняя: " + category.average()), false);
                    appendQuestions(document, category.questions());
                }
            } else {
                appendQuestions(document, detail.questions());
            }
            document.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось сформировать DOCX", ex);
        }
    }

    private void appendQuestions(XWPFDocument document, java.util.List<ResultDtos.QuestionResultDto> questions) {
        int index = 1;
        for (ResultDtos.QuestionResultDto question : questions) {
            heading(document, index++ + ". " + question.text(), 12);
            paragraph(document, "Ответов: " + question.answersCount(), false);
            if (question.average() != null) {
                paragraph(document, "Средняя оценка: " + question.average(), false);
            }
            question.distribution().forEach((option, count) ->
                    paragraph(document, "  • " + option + ": " + count, false));
            if (!question.textAnswers().isEmpty()) {
                for (ResultDtos.TextAnswerDto answer : question.textAnswers()) {
                    String author = answer.respondentName() == null ? "" : " (" + answer.respondentName() + ")";
                    paragraph(document, "  — " + answer.value() + author, false);
                }
            }
        }
    }

    private void heading(XWPFDocument document, String text, int size) {
        XWPFParagraph paragraph = document.createParagraph();
        XWPFRun run = paragraph.createRun();
        run.setBold(true);
        run.setFontSize(size);
        run.setText(text);
    }

    private void paragraph(XWPFDocument document, String text, boolean bold) {
        XWPFParagraph paragraph = document.createParagraph();
        XWPFRun run = paragraph.createRun();
        run.setBold(bold);
        run.setText(text);
    }

    private String categoryLabel(ResultDtos.CategoryResultDto category) {
        return switch (category.category()) {
            case SELF -> "Самооценка";
            case MANAGER -> "Руководитель";
            case PEER -> "Коллеги";
            case SUBORDINATE -> "Подчинённые";
        };
    }
}
