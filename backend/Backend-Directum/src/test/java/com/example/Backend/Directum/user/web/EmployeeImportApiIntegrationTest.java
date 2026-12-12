package com.example.Backend.Directum.user.web;

import com.example.Backend.Directum.ApiIntegrationTestSupport;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeImportApiIntegrationTest extends ApiIntegrationTestSupport {

    private byte[] xlsx(String email) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Сотрудники");
            Row header = sheet.createRow(0);
            String[] headers = {"ФИО", "Email", "Должность", "Подразделение", "Email руководителя", "Дата приёма"};
            for (int i = 0; i < headers.length; i++) {
                header.createCell(i).setCellValue(headers[i]);
            }
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("Интеграционный Сотрудник");
            row.createCell(1).setCellValue(email);
            row.createCell(2).setCellValue("Инженер-программист");
            row.createCell(3).setCellValue("Отдел разработки");
            row.createCell(4).setCellValue("manager@directum.ru");
            row.createCell(5).setCellValue("01.02.2026");
            workbook.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void downloadsImportTemplate() throws Exception {
        MvcResult result = mvc.perform(get("/employees/import/template")
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(1000);
        assertThat(new String(bytes, 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
    }

    @Test
    void importsEmployeeFromXlsx() throws Exception {
        String email = "import-" + System.nanoTime() + "@directum.ru";
        MockMultipartFile file = new MockMultipartFile(
                "file", "employees.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                xlsx(email));

        mvc.perform(multipart("/employees/import")
                        .file(file)
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.added").value(1))
                .andExpect(jsonPath("$.errors").isEmpty());

        mvc.perform(get("/employees?search=" + email)
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value(email))
                .andExpect(jsonPath("$[0].fullName").value("Интеграционный Сотрудник"));
    }

    @Test
    void rejectsNonExcelFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "employees.txt", "text/plain", "not excel".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/employees/import")
                        .file(file)
                        .header("Authorization", "Bearer " + hrToken()))
                .andExpect(status().isBadRequest());
    }
}
