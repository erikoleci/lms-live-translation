package com.tili.livetranslation.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Staff account. {@code id} is what live_session.teacher_id refers to. */
@Entity
@Table(name = "app_user")
public class AppUser extends PanacheEntityBase {

    @Id
    @GeneratedValue
    public UUID id;

    @Column(nullable = false, unique = true)
    public String email;

    @Column(name = "password_hash", nullable = false)
    public String passwordHash;

    @Column(name = "full_name", nullable = false)
    public String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public UserRole role;

    public String institution;

    /** For teachers: the admin that manages them. */
    @Column(name = "admin_id")
    public UUID adminId;

    @Column(nullable = false)
    public boolean active = true;

    @Column(name = "must_change_password", nullable = false)
    public boolean mustChangePassword = true;

    @Column(name = "token_version", nullable = false)
    public int tokenVersion = 0;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt = Instant.now();

    @Column(name = "last_login_at")
    public Instant lastLoginAt;

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static AppUser findByEmail(String email) {
        return find("email", normalizeEmail(email)).firstResult();
    }

    public static List<AppUser> teachersOf(UUID adminId) {
        return list("adminId = ?1 order by fullName", adminId);
    }

    /** True when {@code teacherId} is an account managed by this admin. */
    public static boolean isManagedBy(String teacherId, String adminId) {
        try {
            return count("id = ?1 and adminId = ?2", UUID.fromString(teacherId), UUID.fromString(adminId)) > 0;
        } catch (IllegalArgumentException | NullPointerException e) {
            return false; // ids that don't come from app_user (e.g. an external identity provider)
        }
    }
}
