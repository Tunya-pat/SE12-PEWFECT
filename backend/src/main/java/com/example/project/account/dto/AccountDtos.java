package com.example.project.account.dto;

import com.example.project.account.model.User;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AccountDtos {
    private AccountDtos() {}

    public record Signup(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String phone,
            @NotBlank @Size(min = 8, max = 128) String password,
            @Pattern(regexp = "customer|shop") @NotBlank String role,
            @AssertTrue boolean consent,
            boolean marketingConsent
    ) {}

    public record Login(@NotBlank @Email @Size(max = 254) String email,
                        @NotBlank @Size(max = 128) String password) {}

    public record Code(@NotBlank @Pattern(regexp = "[0-9]{6}") String code) {}

    public record GoogleSignupDetails(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String phone,
            @NotBlank @Size(min = 8, max = 128) String password
    ) {}

    public record Contact(@NotBlank @Email @Size(max = 254) String email) {}

    public record PasswordReset(@NotBlank @Size(min = 8, max = 128) String password) {}

    public record PasswordChange(@NotBlank @Size(max = 128) String currentPassword,
                                 @NotBlank @Size(min = 8, max = 128) String password) {}

    public record ProfileUpdate(@NotBlank @Size(max = 120) String fullName,
                                @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String phone,
                                @Size(max = 400) String address) {}

    public record Preferences(boolean serviceNotifications, boolean marketingConsent) {}

    public record Challenge(String reference, Instant expiresAt) {}

    public record ProfileImageUpdate(String profileImageUrl) {}

    public record Profile(String id, String fullName, String email, String phone, String address,
                          String role, Instant createdAt, Preferences preferences, String profileImageUrl) {
        public static Profile from(User user, String role, Preferences preferences) {
            return new Profile(user.id(), user.fullName(), user.email(), user.phone(), user.address(),
                    role, user.createdAt(), preferences, user.profileImage() == null ? null : user.profileImage().url());
        }
    }
}
