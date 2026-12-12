package com.example.Backend.Directum.user.importer;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter: превращает XLS/XLSX (Apache POI) в список доменных строк.
 * Структура столбцов валидируется до чтения данных (FR-05 AC-1).
 */
@Component
public class PoiEmployeeImportParser implements EmployeeImportParser {

    private static final DateTimeFormatter[] DATE_FORMATS = {
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("d.M.yyyy"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    };

    /**
     * Синонимы заголовков: русские подписи из шаблона Excel (FR-05) и
     * англоязычные/технические варианты приводятся к каноническим ключам.
     */
    private static final Map<String, String> HEADER_ALIASES = headerAliases();

    private static Map<String, String> headerAliases() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("idсотрудника", "employeeid");
        aliases.put("employeeid", "employeeid");
        aliases.put("фио", "fullname");
        aliases.put("fullname", "fullname");
        aliases.put("email", "email");
        aliases.put("должность", "position");
        aliases.put("position", "position");
        aliases.put("подразделение", "department");
        aliases.put("department", "department");
        aliases.put("idподразделения", "departmentid");
        aliases.put("departmentid", "departmentid");
        aliases.put("idродительскогоподразделения", "parentdepartmentid");
        aliases.put("parentdepartmentid", "parentdepartmentid");
        aliases.put("emailруководителя", "manageremail");
        aliases.put("manageremail", "manageremail");
        aliases.put("managerid", "managerid");
        aliases.put("emailнаставника", "mentoremail");
        aliases.put("mentoremail", "mentoremail");
        aliases.put("датанайма", "hiredate");
        aliases.put("датаприема", "hiredate");
        aliases.put("hiredate", "hiredate");
        return aliases;
    }

    @Override
    public List<EmployeeImportRow> parse(InputStream inputStream) throws IOException {
        List<EmployeeImportRow> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) {
                throw new ImportValidationException(ImportReport.failed(List.of(
                        new ImportError(1, "Файл пуст: отсутствует строка заголовков"))));
            }
            Map<String, Integer> columns = readHeaders(headerRow);
            validateHeaders(columns);

            DataFormatter formatter = new DataFormatter();
            for (int i = headerRow.getRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }
                rows.add(new EmployeeImportRow(
                        i + 1,
                        cell(row, columns.get("employeeid"), formatter),
                        cell(row, columns.get("fullname"), formatter),
                        cell(row, columns.get("email"), formatter),
                        cell(row, columns.get("position"), formatter),
                        cell(row, columns.get("departmentid"), formatter),
                        cell(row, columns.get("department"), formatter),
                        cell(row, columns.get("parentdepartmentid"), formatter),
                        cell(row, columns.get("managerid"), formatter),
                        cell(row, columns.get("manageremail"), formatter),
                        cell(row, columns.get("mentoremail"), formatter),
                        date(row, columns.get("hiredate"))
                ));
            }
        }
        return rows;
    }

    private Map<String, Integer> readHeaders(Row headerRow) {
        Map<String, Integer> columns = new HashMap<>();
        DataFormatter formatter = new DataFormatter();
        for (int i = headerRow.getFirstCellNum(); i < headerRow.getLastCellNum(); i++) {
            String normalized = normalize(formatter.formatCellValue(headerRow.getCell(i)));
            String canonical = HEADER_ALIASES.getOrDefault(normalized, normalized);
            columns.put(canonical, i);
        }
        return columns;
    }

    private void validateHeaders(Map<String, Integer> columns) {
        List<ImportError> errors = new ArrayList<>();
        if (!columns.containsKey("fullname")) {
            errors.add(new ImportError(1, "Не найден обязательный столбец «ФИО»"));
        }
        if (!columns.containsKey("email")) {
            errors.add(new ImportError(1, "Не найден обязательный столбец «Email»"));
        }
        if (!columns.containsKey("departmentid") && !columns.containsKey("department")) {
            errors.add(new ImportError(1,
                    "Не найден столбец подразделения: добавьте «ID подразделения» или «Подразделение»"));
        }
        if (!columns.containsKey("managerid") && !columns.containsKey("manageremail")) {
            errors.add(new ImportError(1,
                    "Не найден столбец руководителя: «ID руководителя» или «Email руководителя»"));
        }
        if (!errors.isEmpty()) {
            throw new ImportValidationException(ImportReport.failed(errors));
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase()
                .replace("ё", "е")
                .replaceAll("[^a-zа-я0-9]", "");
    }

    private String cell(Row row, Integer index, DataFormatter formatter) {
        if (index == null) {
            return null;
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return null;
        }
        String value = formatter.formatCellValue(cell);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private LocalDate date(Row row, Integer index) {
        if (index == null) {
            return null;
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
        String value = new DataFormatter().formatCellValue(cell);
        if (value == null || value.isBlank()) {
            return null;
        }
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(value.trim(), formatter);
            } catch (DateTimeParseException ignored) {
                // пробуем следующий формат
            }
        }
        return null;
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int i = row.getFirstCellNum(); i < row.getLastCellNum(); i++) {
            if (!formatter.formatCellValue(row.getCell(i)).isBlank()) {
                return false;
            }
        }
        return true;
    }
}
