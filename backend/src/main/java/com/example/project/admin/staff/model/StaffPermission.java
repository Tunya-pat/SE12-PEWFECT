package com.example.project.admin.staff.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "staff_permissions")
public record StaffPermission(
        @Id String id,
        String staffId,
        List<String> permissions,
        String updatedBy,
        Instant updatedAt
) {}
