package com.example.project.admin.platform.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "announcements")
public record Announcement(
        @Id String id,
        String title,
        String content,
        List<String> targetRoles,
        String status,
        Instant publishedAt,
        String createdBy
) {}
