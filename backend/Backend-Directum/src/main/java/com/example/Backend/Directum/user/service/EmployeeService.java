package com.example.Backend.Directum.user.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.domain.Department;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import com.example.Backend.Directum.user.repository.DepartmentRepository;
import com.example.Backend.Directum.user.web.DepartmentDto;
import com.example.Backend.Directum.user.web.EmployeeDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class EmployeeService {

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    public EmployeeService(AppUserRepository userRepository,
                           DepartmentRepository departmentRepository) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
    }

    public List<EmployeeDto> list(String search, String department) {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String dept = department == null ? "" : department.trim().toLowerCase(Locale.ROOT);
        return userRepository.findAllByActiveTrueOrderByFullNameAsc().stream()
                .filter(user -> query.isEmpty()
                        || user.getFullName().toLowerCase(Locale.ROOT).contains(query)
                        || (user.getEmail() != null && user.getEmail().toLowerCase(Locale.ROOT).contains(query))
                        || (user.getPosition() != null && user.getPosition().toLowerCase(Locale.ROOT).contains(query)))
                .filter(user -> dept.isEmpty()
                        || (user.getDepartment() != null
                        && user.getDepartment().getName().toLowerCase(Locale.ROOT).equals(dept)))
                .map(EmployeeDto::from)
                .toList();
    }

    public record ParticipantOption(UUID id, String fullName, String department) {}

    public List<ParticipantOption> participantOptions() {
        return userRepository.findAllByActiveTrueOrderByFullNameAsc().stream()
                .map(user -> new ParticipantOption(user.getId(), user.getFullName(),
                        user.getDepartment() == null ? null : user.getDepartment().getName()))
                .toList();
    }

    public EmployeeDto get(UUID id) {
        return EmployeeDto.from(findUser(id));
    }

    public AppUser findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Сотрудник не найден"));
    }

    public List<DepartmentDto> departments() {
        return departmentRepository.findAllByOrderByNameAsc().stream()
                .map(d -> new DepartmentDto(
                        d.getId(), d.getName(),
                        d.getParent() == null ? null : d.getParent().getId(),
                        d.getParent() == null ? null : d.getParent().getName()))
                .toList();
    }

    @Transactional
    public EmployeeDto update(UUID id, UpdateEmployeeRequest request) {
        AppUser user = findUser(id);
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.managerId() != null) {
            AppUser manager = request.managerId().equals(id) ? null : findUser(request.managerId());
            user.setManager(manager);
        }
        if (request.departmentId() != null) {
            Department department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> ApiException.notFound("Подразделение не найдено"));
            user.setDepartment(department);
        }
        if (request.position() != null) {
            user.setPosition(request.position());
        }
        return EmployeeDto.from(userRepository.save(user));
    }

    @Transactional
    public void deactivate(UUID id) {
        AppUser user = findUser(id);
        user.setActive(false);
        userRepository.save(user);
    }

    public record UpdateEmployeeRequest(Role role, UUID managerId, UUID departmentId, String position) {
    }
}
