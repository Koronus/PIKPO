package com.example.Backend.Directum.user.web;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.user.domain.AppUser;

import java.time.LocalDate;
import java.util.UUID;

public record EmployeeDto(
        UUID id,
        String fullName,
        String firstName,
        String email,
        String position,
        Role role,
        UUID departmentId,
        String department,
        UUID managerId,
        String managerName,
        UUID mentorId,
        String mentorName,
        LocalDate hireDate,
        boolean active
) {
    public static EmployeeDto from(AppUser user) {
        return new EmployeeDto(
                user.getId(),
                user.getFullName(),
                user.firstName(),
                user.getEmail(),
                user.getPosition(),
                user.getRole(),
                user.getDepartment() == null ? null : user.getDepartment().getId(),
                user.getDepartment() == null ? null : user.getDepartment().getName(),
                user.getManager() == null ? null : user.getManager().getId(),
                user.getManager() == null ? null : user.getManager().getFullName(),
                user.getMentor() == null ? null : user.getMentor().getId(),
                user.getMentor() == null ? null : user.getMentor().getFullName(),
                user.getHireDate(),
                user.isActive()
        );
    }
}
