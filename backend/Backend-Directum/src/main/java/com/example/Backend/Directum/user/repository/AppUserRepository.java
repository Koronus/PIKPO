package com.example.Backend.Directum.user.repository;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.user.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    Optional<AppUser> findByExternalId(String externalId);

    boolean existsByEmailIgnoreCase(String email);

    List<AppUser> findAllByActiveTrueOrderByFullNameAsc();

    List<AppUser> findByDepartmentId(UUID departmentId);

    List<AppUser> findByRole(Role role);
}
