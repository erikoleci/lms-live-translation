package com.tili.livetranslation.dto;

import com.tili.livetranslation.domain.AppUser;

import java.time.Instant;
import java.util.UUID;

/** Requests and responses of /api/auth and /api/users. Password hashes never leave the server. */
public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(String email, String password) {}

    public record LoginResponse(String token, Instant expiresAt, Account user) {}

    public record ChangePasswordRequest(String currentPassword, String newPassword) {}

    /** The signed-in person. */
    public record Account(UUID id, String email, String fullName, String role, String institution,
                          boolean mustChangePassword) {
        public static Account from(AppUser u) {
            return new Account(u.id, u.email, u.fullName, u.role.name(), u.institution, u.mustChangePassword);
        }
    }

    public record CreateUserRequest(String email, String fullName, String institution) {}

    /** Null fields stay unchanged. */
    public record UpdateUserRequest(String email, String fullName, String institution, Boolean active) {}

    /** One row of the admin / teacher lists. */
    public record UserRow(UUID id, String email, String fullName, String role, String institution,
                          UUID adminId, String adminName, boolean active, boolean mustChangePassword,
                          Instant createdAt, Instant lastLoginAt,
                          long teacherCount, long sessionCount, long totalMinutes) {}

    /** temporaryPassword is shown once and only its hash is stored. */
    public record UserWithPassword(UserRow user, String temporaryPassword) {}
}
