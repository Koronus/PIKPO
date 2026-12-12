package com.example.Backend.Directum.template.repository;

import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TemplateRepository extends JpaRepository<Template, UUID> {

    List<Template> findAllByOrderByUpdatedAtDesc();

    List<Template> findByStatusOrderByTitleAsc(TemplateStatus status);
}
