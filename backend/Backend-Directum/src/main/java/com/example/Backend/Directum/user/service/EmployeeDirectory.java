package com.example.Backend.Directum.user.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Межмодульный порт доступа к справочнику сотрудников.
 * Другие доменные модули не ходят напрямую в AppUserRepository (ADR-005).
 */
@Service
@Transactional(readOnly = true)
public class EmployeeDirectory {

    private final AppUserRepository userRepository;
    private final EmployeeHierarchyService hierarchyService;

    public EmployeeDirectory(AppUserRepository userRepository,
                             EmployeeHierarchyService hierarchyService) {
        this.userRepository = userRepository;
        this.hierarchyService = hierarchyService;
    }

    public AppUser require(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Сотрудник не найден"));
    }

    public Optional<AppUser> find(UUID id) {
        return userRepository.findById(id);
    }

    public Optional<AppUser> findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email);
    }

    public Optional<AppUser> findByExternalId(String externalId) {
        return userRepository.findByExternalId(externalId);
    }

    public List<AppUser> activeUsers() {
        return userRepository.findAllByActiveTrueOrderByFullNameAsc();
    }

    public List<AppUser> usersByRole(Role role) {
        return userRepository.findByRole(role);
    }

    public Set<UUID> subordinateIds(UUID managerId) {
        return hierarchyService.subordinateIds(managerId);
    }

    public Set<UUID> employeesInDepartmentSubtree(UUID departmentId) {
        return hierarchyService.employeeIdsInDepartments(
                hierarchyService.departmentSubtreeIds(departmentId));
    }
}
