package com.example.Backend.Directum.user.importer;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.domain.Department;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import com.example.Backend.Directum.user.repository.DepartmentRepository;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Импорт организационной структуры (FR-05, FR-16):
 * - upsert по внешнему ID/email;
 * - связи руководитель-подчинённый разрешаются после чтения всех строк;
 * - ошибки собираются с номерами строк, импорт прерывается и откатывается.
 */
@Service
public class EmployeeImportService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final EmployeeImportParser parser;
    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    public EmployeeImportService(EmployeeImportParser parser,
                                 AppUserRepository userRepository,
                                 DepartmentRepository departmentRepository) {
        this.parser = parser;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional
    public ImportReport importFile(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
            throw ApiException.badRequest("Поддерживаются только файлы .XLSX и .XLS");
        }

        List<EmployeeImportRow> rows;
        try (InputStream inputStream = file.getInputStream()) {
            rows = parser.parse(inputStream);
        } catch (IOException ex) {
            throw ApiException.badRequest("Не удалось прочитать Excel-файл");
        }
        if (rows.isEmpty()) {
            return new ImportReport("SUCCESS", 0, 0, 0, 0, List.of());
        }

        List<ImportError> errors = new ArrayList<>();
        Map<String, Department> departments = new LinkedHashMap<>();
        Map<String, Department> departmentsByExternalId = new HashMap<>();
        Map<String, Department> departmentsByName = new HashMap<>();
        for (Department department : departmentRepository.findAll()) {
            departments.put(departmentKey(department.getExternalId(), department.getName()), department);
            if (department.getExternalId() != null) {
                departmentsByExternalId.put(department.getExternalId(), department);
            }
            departmentsByName.put(department.getName().toLowerCase(Locale.ROOT), department);
        }

        int departmentsCreated = 0;
        int departmentsUpdated = 0;
        Map<String, String> parentByDepartmentKey = new HashMap<>();
        Map<String, String> departmentNameByKey = new HashMap<>();

        for (EmployeeImportRow row : rows) {
            String departmentExternalId = trim(row.departmentExternalId());
            String departmentName = trim(row.departmentName());
            if (departmentExternalId == null && departmentName == null) {
                errors.add(new ImportError(row.rowNumber(), "Не указано подразделение сотрудника"));
                continue;
            }
            String key = departmentKey(departmentExternalId,
                    departmentName == null ? departmentExternalId : departmentName);
            Department department = departments.get(key);
            boolean created = false;
            if (department == null && departmentExternalId != null) {
                department = departmentsByExternalId.get(departmentExternalId);
            }
            if (department == null && departmentName != null) {
                department = departmentsByName.get(departmentName.toLowerCase(Locale.ROOT));
            }
            if (department == null) {
                department = new Department();
                created = true;
            }
            if (departmentExternalId != null) {
                department.setExternalId(departmentExternalId);
                departmentsByExternalId.put(departmentExternalId, department);
            }
            if (departmentName != null) {
                department.setName(departmentName);
                departmentsByName.put(departmentName.toLowerCase(Locale.ROOT), department);
            }
            departments.put(key, department);
            departmentNameByKey.put(key, department.getName());
            if (trim(row.parentDepartmentExternalId()) != null) {
                parentByDepartmentKey.put(key, trim(row.parentDepartmentExternalId()));
            }
            if (created) {
                departmentsCreated++;
            } else {
                departmentsUpdated++;
            }
        }

        // Сохраняем подразделения, чтобы получить идентификаторы до разрешения parent.
        departmentRepository.saveAll(departments.values());

        for (Map.Entry<String, String> entry : parentByDepartmentKey.entrySet()) {
            Department child = departments.get(entry.getKey());
            Department parent = departmentsByExternalId.get(entry.getValue());
            if (parent == null) {
                errors.add(new ImportError(1,
                        "Не найдено родительское подразделение с ID «" + entry.getValue() + "»"));
                continue;
            }
            child.setParent(parent);
        }
        detectDepartmentCycles(departments.values(), errors);
        departmentRepository.saveAll(departments.values());

        // Загружаем всех пользователей и готовим индексы.
        Map<String, AppUser> usersByExternalId = new HashMap<>();
        Map<String, AppUser> usersByEmail = new HashMap<>();
        List<AppUser> allUsers = userRepository.findAll();
        for (AppUser user : allUsers) {
            if (user.getExternalId() != null) {
                usersByExternalId.put(user.getExternalId(), user);
            }
            usersByEmail.put(user.getEmail().toLowerCase(Locale.ROOT), user);
        }

        int added = 0;
        int updated = 0;
        Map<String, AppUser> touched = new LinkedHashMap<>();
        Map<String, String> managerKeyByUser = new HashMap<>();
        Map<String, String> mentorKeyByUser = new HashMap<>();

        for (EmployeeImportRow row : rows) {
            String email = trim(row.email());
            String fullName = trim(row.fullName());
            if (fullName == null) {
                errors.add(new ImportError(row.rowNumber(), "Не заполнено ФИО"));
                continue;
            }
            if (email == null || !EMAIL.matcher(email).matches()) {
                errors.add(new ImportError(row.rowNumber(), "Некорректный email: " + email));
                continue;
            }
            String externalId = trim(row.externalId());
            AppUser user = externalId == null ? null : usersByExternalId.get(externalId);
            if (user == null) {
                user = usersByEmail.get(email.toLowerCase(Locale.ROOT));
            }
            boolean created = user == null;
            if (created) {
                user = new AppUser();
                user.setRole(com.example.Backend.Directum.common.domain.Role.EMPLOYEE);
                user.setCreatedAt(java.time.Instant.now());
            }
            user.setExternalId(externalId);
            user.setFullName(fullName);
            user.setEmail(email);
            user.setPosition(trim(row.position()));
            if (row.hireDate() != null) {
                user.setHireDate(row.hireDate());
            }
            String departmentExternalId = trim(row.departmentExternalId());
            String departmentName = trim(row.departmentName());
            Department department = departments.get(departmentKey(departmentExternalId,
                    departmentName == null ? departmentExternalId : departmentName));
            if (department != null) {
                user.setDepartment(department);
            }
            usersByEmail.put(email.toLowerCase(Locale.ROOT), user);
            if (externalId != null) {
                usersByExternalId.put(externalId, user);
            }
            String userKey = userKey(externalId, email);
            touched.put(userKey, user);
            if (trim(row.managerExternalId()) != null) {
                managerKeyByUser.put(userKey, "ext:" + trim(row.managerExternalId()));
            } else if (trim(row.managerEmail()) != null) {
                managerKeyByUser.put(userKey, "email:" + trim(row.managerEmail()).toLowerCase(Locale.ROOT));
            }
            if (trim(row.mentorEmail()) != null) {
                mentorKeyByUser.put(userKey, trim(row.mentorEmail()).toLowerCase(Locale.ROOT));
            }
            if (created) {
                added++;
            } else {
                updated++;
            }
        }

        for (Map.Entry<String, String> entry : managerKeyByUser.entrySet()) {
            AppUser user = touched.get(entry.getKey());
            AppUser manager = resolveUser(entry.getValue(), usersByExternalId, usersByEmail);
            if (manager == null) {
                errors.add(new ImportError(1,
                        "Не найден руководитель «" + entry.getValue().replaceFirst("^(ext|email):", "") + "»"));
                continue;
            }
            if (manager.getId() != null && manager.getId().equals(user.getId())) {
                errors.add(new ImportError(1, "Сотрудник не может быть руководителем самому себе"));
                continue;
            }
            user.setManager(manager);
        }
        for (Map.Entry<String, String> entry : mentorKeyByUser.entrySet()) {
            AppUser user = touched.get(entry.getKey());
            AppUser mentor = usersByEmail.get(entry.getValue());
            if (mentor == null) {
                errors.add(new ImportError(1, "Не найден наставник «" + entry.getValue() + "»"));
                continue;
            }
            user.setMentor(mentor);
        }

        detectManagerCycles(touched.values(), errors);
        if (!errors.isEmpty()) {
            throw new ImportValidationException(ImportReport.failed(errors));
        }

        userRepository.saveAll(touched.values());
        return new ImportReport("SUCCESS", added, updated, departmentsCreated, departmentsUpdated, List.of());
    }

    private void detectDepartmentCycles(Iterable<Department> departments, List<ImportError> errors) {
        for (Department department : departments) {
            Set<UUID> visited = new HashSet<>();
            Department current = department;
            while (current != null && current.getParent() != null) {
                if (current.getId() != null && !visited.add(current.getId())) {
                    errors.add(new ImportError(1,
                            "Циклическая зависимость подразделений: «" + department.getName() + "»"));
                    break;
                }
                current = current.getParent();
            }
        }
    }

    private void detectManagerCycles(Iterable<AppUser> users, List<ImportError> errors) {
        for (AppUser user : users) {
            Set<UUID> visited = new HashSet<>();
            AppUser current = user;
            while (current != null && current.getManager() != null) {
                if (current.getId() != null && !visited.add(current.getId())) {
                    errors.add(new ImportError(1,
                            "Циклическая зависимость руководителей: «" + user.getFullName() + "»"));
                    break;
                }
                current = current.getManager();
            }
        }
    }

    private AppUser resolveUser(String key, Map<String, AppUser> byExternalId, Map<String, AppUser> byEmail) {
        if (key.startsWith("ext:")) {
            return byExternalId.get(key.substring(4));
        }
        if (key.startsWith("email:")) {
            return byEmail.get(key.substring(6));
        }
        return byEmail.get(key);
    }

    private String departmentKey(String externalId, String name) {
        if (externalId != null && !externalId.isBlank()) {
            return "ext:" + externalId;
        }
        return "name:" + (name == null ? "" : name.toLowerCase(Locale.ROOT));
    }

    private String userKey(String externalId, String email) {
        if (externalId != null && !externalId.isBlank()) {
            return "ext:" + externalId;
        }
        return "email:" + email.toLowerCase(Locale.ROOT);
    }

    private String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Шаблон Excel для HR (FR-05): снижает риск ошибок структуры столбцов.
     */
    public byte[] buildTemplate() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Сотрудники");
            String[] headers = {
                    "ID сотрудника", "ФИО", "Email", "Должность", "Подразделение",
                    "ID подразделения", "ID родительского подразделения",
                    "Email руководителя", "Email наставника", "Дата найма"
            };
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                var cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 24 * 256);
            }
            Row sample = sheet.createRow(1);
            sample.createCell(0).setCellValue("EMP-001");
            sample.createCell(1).setCellValue("Иванов Иван Иванович");
            sample.createCell(2).setCellValue("ivanov@directum.ru");
            sample.createCell(3).setCellValue("Разработчик");
            sample.createCell(4).setCellValue("Отдел разработки");
            sample.createCell(5).setCellValue("DEPT-IT");
            sample.createCell(6).setCellValue("");
            sample.createCell(7).setCellValue("manager@directum.ru");
            sample.createCell(8).setCellValue("");
            sample.createCell(9).setCellValue(LocalDate.now().toString());
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось сформировать шаблон Excel", ex);
        }
    }
}
