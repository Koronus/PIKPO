package com.example.Backend.Directum.user.web;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.user.importer.EmployeeImportService;
import com.example.Backend.Directum.user.importer.ImportReport;
import com.example.Backend.Directum.user.service.EmployeeHierarchyService;
import com.example.Backend.Directum.user.service.EmployeeService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/employees")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeHierarchyService hierarchyService;
    private final EmployeeImportService importService;

    public EmployeeController(EmployeeService employeeService,
                              EmployeeHierarchyService hierarchyService,
                              EmployeeImportService importService) {
        this.employeeService = employeeService;
        this.hierarchyService = hierarchyService;
        this.importService = importService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    public List<EmployeeDto> list(@RequestParam(required = false) String search,
                                  @RequestParam(required = false) String department) {
        return employeeService.list(search, department);
    }

    @GetMapping("/participants")
    public List<EmployeeService.ParticipantOption> participants() {
        return employeeService.participantOptions();
    }

    @GetMapping("/me")
    public EmployeeDto me(@AuthenticationPrincipal AuthenticatedUser user) {
        return employeeService.get(user.id());
    }

    @GetMapping("/departments")
    public List<DepartmentDto> departments() {
        return employeeService.departments();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    public EmployeeDto get(@PathVariable UUID id) {
        return employeeService.get(id);
    }

    @GetMapping("/{id}/subordinates")
    @PreAuthorize("hasAnyRole('HR','MANAGER')")
    public List<UUID> subordinates(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        if (user.role() == Role.MANAGER && !user.id().equals(id)) {
            throw com.example.Backend.Directum.common.error.ApiException.forbidden(
                    "Руководитель может запрашивать только своё дерево подчинённых");
        }
        return hierarchyService.subordinateIds(id).stream().toList();
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('HR')")
    public EmployeeDto update(@PathVariable UUID id, @RequestBody EmployeeService.UpdateEmployeeRequest request) {
        return employeeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('HR')")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id) {
        employeeService.deactivate(id);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('HR')")
    public ImportReport importEmployees(@RequestPart("file") MultipartFile file) {
        return importService.importFile(file);
    }

    @GetMapping("/import/template")
    @PreAuthorize("hasRole('HR')")
    public ResponseEntity<byte[]> template() {
        byte[] body = importService.buildTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("employee-import-template.xlsx", StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }
}
