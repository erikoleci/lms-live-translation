package com.tili.livetranslation.security;

import com.tili.livetranslation.domain.AppUser;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.exception.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Small helper around SecurityIdentity for ownership checks (spec 10 integration requirements). */
@RequestScoped
public class CurrentUser {

    @Inject
    SecurityIdentity identity;

    public boolean isAuthenticated() {
        return identity != null && !identity.isAnonymous();
    }

    public String id() {
        return isAuthenticated() ? identity.getPrincipal().getName() : null;
    }

    /** Platform owner: sees and configures everything. */
    public boolean isSuperAdmin() {
        return isAuthenticated() && identity.hasRole(Roles.SUPERADMIN);
    }

    /** Institution admin (limited to its own teachers) or the superadmin. */
    public boolean isAdmin() {
        return isSuperAdmin() || (isAuthenticated() && identity.hasRole(Roles.ADMIN));
    }

    public boolean isTeacher() {
        return isAdmin() || (isAuthenticated() && identity.hasRole(Roles.TEACHER));
    }

    public String requireTeacher() {
        requireReadyAccount();
        if (!isTeacher()) throw new ForbiddenException("Only teachers can perform this action.");
        return id();
    }

    public void requireAdmin() {
        requireReadyAccount();
        if (!isAdmin()) throw new ForbiddenException("Admin role required.");
    }

    public void requireSuperAdmin() {
        requireReadyAccount();
        if (!isSuperAdmin()) throw new ForbiddenException("Superadmin role required.");
    }

    /**
     * Teacher ids whose sessions this user may see; empty means no restriction (superadmin).
     * An admin sees its own teachers, a teacher only itself.
     */
    public Optional<List<String>> visibleTeacherIds() {
        if (isSuperAdmin()) return Optional.empty();
        List<String> ids = new ArrayList<>(List.of(id()));
        if (isAdmin()) {
            uuid(id()).ifPresent(adminId -> AppUser.teachersOf(adminId).forEach(t -> ids.add(t.id.toString())));
        }
        return Optional.of(ids);
    }

    /** The session's teacher, that teacher's admin, or the superadmin. */
    public boolean ownsOrAdmin(LiveSession session) {
        if (!isAuthenticated()) return false;
        return isSuperAdmin()
                || (isTeacher() && id().equals(session.teacherId))
                || (isAdmin() && AppUser.isManagedBy(session.teacherId, id()));
    }

    public void requireOwnerOrAdmin(LiveSession session) {
        requireReadyAccount();
        if (!ownsOrAdmin(session)) throw new ForbiddenException("Only the session's teacher or an admin can do this.");
    }

    private void requireReadyAccount() {
        if (!isAuthenticated()) throw new UnauthorizedException("Login required.");
        if (Boolean.TRUE.equals(identity.getAttribute(LoginTokenAuthMechanism.MUST_CHANGE_PASSWORD))) {
            throw new ForbiddenException("Ndryshoni fillimisht fjalëkalimin e përkohshëm.");
        }
    }

    private static Optional<UUID> uuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
