package com.example.Backend.Directum.user.service;

import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.domain.Department;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import com.example.Backend.Directum.user.repository.DepartmentRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Обход дерева подчинённости и подразделений (FR-09, FR-16).
 * Используется стратегией доступа руководителя и фильтрацией результатов.
 */
@Service
public class EmployeeHierarchyService {

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    public EmployeeHierarchyService(AppUserRepository userRepository,
                                    DepartmentRepository departmentRepository) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
    }

    /**
     * Все прямые и косвенные подчинённые руководителя, без самого руководителя.
     */
    public Set<UUID> subordinateIds(UUID managerId) {
        Map<UUID, List<AppUser>> byManager = new HashMap<>();
        for (AppUser user : userRepository.findAll()) {
            if (user.getManager() != null) {
                byManager.computeIfAbsent(user.getManager().getId(), k -> new ArrayList<>()).add(user);
            }
        }
        Set<UUID> result = new LinkedHashSet<>();
        Deque<UUID> queue = new ArrayDeque<>();
        queue.add(managerId);
        Set<UUID> visited = new HashSet<>();
        visited.add(managerId);
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            for (AppUser subordinate : byManager.getOrDefault(current, List.of())) {
                if (visited.add(subordinate.getId())) {
                    result.add(subordinate.getId());
                    queue.add(subordinate.getId());
                }
            }
        }
        return result;
    }

    public boolean isSubordinate(UUID managerId, UUID employeeId) {
        if (managerId == null || employeeId == null) {
            return false;
        }
        return subordinateIds(managerId).contains(employeeId);
    }

    /**
     * Поддерево подразделений: само подразделение и все вложенные.
     */
    public Set<UUID> departmentSubtreeIds(UUID departmentId) {
        Map<UUID, List<Department>> byParent = new HashMap<>();
        for (Department department : departmentRepository.findAll()) {
            if (department.getParent() != null) {
                byParent.computeIfAbsent(department.getParent().getId(), k -> new ArrayList<>()).add(department);
            }
        }
        Set<UUID> result = new LinkedHashSet<>();
        Deque<UUID> queue = new ArrayDeque<>();
        queue.add(departmentId);
        Set<UUID> visited = new HashSet<>();
        visited.add(departmentId);
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            result.add(current);
            for (Department child : byParent.getOrDefault(current, List.of())) {
                if (visited.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }
        return result;
    }

    /**
     * Сотрудники, входящие в указанные подразделения.
     */
    public Set<UUID> employeeIdsInDepartments(Set<UUID> departmentIds) {
        Set<UUID> result = new LinkedHashSet<>();
        for (AppUser user : userRepository.findAll()) {
            if (user.getDepartment() != null && departmentIds.contains(user.getDepartment().getId())) {
                result.add(user.getId());
            }
        }
        return result;
    }
}
