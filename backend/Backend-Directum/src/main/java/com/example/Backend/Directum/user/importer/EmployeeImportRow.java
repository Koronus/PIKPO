package com.example.Backend.Directum.user.importer;

import java.time.LocalDate;

/**
 * Одна строка Excel-файла после разбора. Парсер (Adapter над Apache POI)
 * не пишет в БД, а отдаёт доменные строки сервису импорта.
 */
public record EmployeeImportRow(
        int rowNumber,
        String externalId,
        String fullName,
        String email,
        String position,
        String departmentExternalId,
        String departmentName,
        String parentDepartmentExternalId,
        String managerExternalId,
        String managerEmail,
        String mentorEmail,
        LocalDate hireDate
) {
}
