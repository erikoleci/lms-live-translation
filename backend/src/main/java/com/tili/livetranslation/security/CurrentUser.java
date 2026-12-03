package com.tili.livetranslation.security;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.exception.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;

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

    public boolean isAdmin() {
        return isAuthenticated() && identity.hasRole(Roles.ADMIN);
    }

    public boolean isTeacher() {
        return isAuthenticated() && (identity.hasRole(Roles.TEACHER) || identity.hasRole(Roles.ADMIN));
    }

    public String requireTeacher() {
        if (!isAuthenticated()) throw new UnauthorizedException("Login required.");
        if (!isTeacher()) throw new ForbiddenException("Only teachers can perform this action.");
        return id();
    }

    public void requireAdmin() {
        if (!isAuthenticated()) throw new UnauthorizedException("Login required.");
        if (!isAdmin()) throw new ForbiddenException("Admin role required.");
    }

    public boolean ownsOrAdmin(LiveSession session) {
        return isAdmin() || (isAuthenticated() && id().equals(session.teacherId));
    }

    /** Only the session's teacher (or an admin) may control or inspect it. */
    public void requireOwnerOrAdmin(LiveSession session) {
        if (!isAuthenticated()) throw new UnauthorizedException("Login required.");
        if (!ownsOrAdmin(session)) throw new ForbiddenException("Only the session's teacher or an admin can do this.");
    }
}
