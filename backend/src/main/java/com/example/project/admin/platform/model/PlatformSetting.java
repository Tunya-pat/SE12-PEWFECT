package com.example.project.admin.platform.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "platform_settings")
public record PlatformSetting(
        @Id String id,
        String settingKey,
        String settingValue,
        String valueType,
        Instant effectiveAt,
        String updatedBy,
        Instant updatedAt
) {}
