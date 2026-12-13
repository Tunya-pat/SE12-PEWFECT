package com.example.project.account.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "users")
public record User(
        @Id String id,
        String email,
        String phone,
        String passwordHash,
        String fullName,
        String address,
        List<String> roles,
        String status,
        String authProvider,
        String providerUserId,
        String restrictionReason,
        String authVersion,
        Instant createdAt,
        Instant updatedAt,
        ProfileImage profileImage
) {
    @PersistenceCreator
    public User {}

    public User(String id, String email, String phone, String passwordHash, String fullName, String address,
                List<String> roles, String status, String authProvider, String providerUserId, String restrictionReason,
                String authVersion, Instant createdAt, Instant updatedAt) {
        this(id, email, phone, passwordHash, fullName, address, roles, status, authProvider, providerUserId,
                restrictionReason, authVersion, createdAt, updatedAt, null);
    }

    public record ProfileImage(String contentType, byte[] data, String version) {
        public String url() {
            return "/api/account/me/profile-image?v=" + version;
        }
    }
}
