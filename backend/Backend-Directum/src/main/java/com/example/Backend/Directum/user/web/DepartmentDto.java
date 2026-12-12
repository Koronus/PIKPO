package com.example.Backend.Directum.user.web;

import java.util.UUID;

public record DepartmentDto(UUID id, String name, UUID parentId, String parentName) {
}
