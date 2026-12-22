package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.AppUser;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.UserRole;
import com.tili.livetranslation.dto.AuthDtos.*;
import com.tili.livetranslation.exception.*;
import com.tili.livetranslation.security.AuthTokenService;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.security.LoginThrottle;
import com.tili.livetranslation.security.PasswordHasher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Login and account management: superadmin → admins → teachers. */
@ApplicationScoped
public class AccountService {

    public static final int MIN_PASSWORD_LENGTH = 10;
    private static final int MAX_PASSWORD_LENGTH = 200;
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}");

    private record SessionTotals(long sessions, long minutes) {}

    @Inject
    AuthTokenService tokens;

    @Inject
    LoginThrottle throttle;

    @Inject
    CurrentUser current;

    @Inject
    EntityManager em;

    // ---------- signing in ----------

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String email = AppUser.normalizeEmail(req == null ? null : req.email());
        String password = req == null || req.password() == null ? "" : req.password();
        if (email.isEmpty() || password.isEmpty()) {
            throw new BadRequestException("Shkruani email-in dhe fjalëkalimin.");
        }
        throttle.check(email);
        AppUser user = AppUser.findByEmail(email);
        boolean valid = password.length() <= MAX_PASSWORD_LENGTH
                && PasswordHasher.verify(password, user == null ? null : user.passwordHash);
        if (!valid) {
            throttle.failed(email);
            throw new UnauthorizedException("Email-i ose fjalëkalimi nuk është i saktë.");
        }
        throttle.succeeded(email);
        if (!canSignIn(user)) {
            throw new ForbiddenException("Kjo llogari është çaktivizuar. Kontaktoni administratorin tuaj.");
        }
        user.lastLoginAt = Instant.now();
        return signedIn(user);
    }

    @Transactional
    public Account me() {
        return Account.from(signedInUser());
    }

    /** Signs out every other device; the caller gets a fresh token. */
    @Transactional
    public LoginResponse changePassword(ChangePasswordRequest req) {
        AppUser user = signedInUser();
        String key = user.email;
        throttle.check(key);
        if (req == null || !PasswordHasher.verify(req.currentPassword(), user.passwordHash)) {
            throttle.failed(key);
            throw new BadRequestException("Fjalëkalimi aktual nuk është i saktë.");
        }
        String next = req.newPassword() == null ? "" : req.newPassword();
        if (next.length() < MIN_PASSWORD_LENGTH || next.length() > MAX_PASSWORD_LENGTH) {
            throw new BadRequestException("Fjalëkalimi i ri duhet të ketë të paktën " + MIN_PASSWORD_LENGTH + " karaktere.");
        }
        if (next.equals(req.currentPassword())) {
            throw new BadRequestException("Zgjidhni një fjalëkalim të ndryshëm nga ai aktual.");
        }
        user.passwordHash = PasswordHasher.hash(next);
        user.mustChangePassword = false;
        user.tokenVersion++;
        throttle.succeeded(key);
        return signedIn(user);
    }

    // ---------- managing accounts ----------

    /** Superadmin: every admin and teacher. Admin: its own teachers. */
    @Transactional
    public List<UserRow> list() {
        current.requireAdmin();
        List<AppUser> users = current.isSuperAdmin()
                ? AppUser.list("role <> ?1 order by fullName", UserRole.SUPERADMIN)
                : AppUser.teachersOf(accountId());
        return rows(users);
    }

    /** The superadmin creates admins, an admin creates teachers. */
    @Transactional
    public UserWithPassword create(CreateUserRequest req) {
        current.requireAdmin();
        if (req == null) throw new BadRequestException("Plotësoni të dhënat e llogarisë.");
        AppUser user = new AppUser();
        user.email = requireFreeEmail(req.email(), null);
        user.fullName = requireName(req.fullName());
        if (current.isSuperAdmin()) {
            user.role = UserRole.ADMIN;
            user.institution = blankToNull(req.institution());
            if (user.institution == null) throw new BadRequestException("Shkruani emrin e institucionit.");
        } else {
            AppUser admin = signedInUser();
            user.role = UserRole.TEACHER;
            user.adminId = admin.id;
            user.institution = admin.institution;
        }
        String temporary = PasswordHasher.temporaryPassword();
        user.passwordHash = PasswordHasher.hash(temporary);
        user.persist();
        return new UserWithPassword(row(user), temporary);
    }

    @Transactional
    public UserRow update(UUID id, UpdateUserRequest req) {
        AppUser user = managed(id);
        if (req == null) return row(user);
        if (req.email() != null) user.email = requireFreeEmail(req.email(), user.id);
        if (req.fullName() != null) user.fullName = requireName(req.fullName());
        if (req.institution() != null && user.role == UserRole.ADMIN) {
            user.institution = blankToNull(req.institution());
            if (user.institution == null) throw new BadRequestException("Shkruani emrin e institucionit.");
            AppUser.update("institution = ?1 where adminId = ?2", user.institution, user.id);
        }
        if (req.active() != null) user.active = req.active();
        return row(user);
    }

    @Transactional
    public UserWithPassword resetPassword(UUID id) {
        AppUser user = managed(id);
        String temporary = PasswordHasher.temporaryPassword();
        user.passwordHash = PasswordHasher.hash(temporary);
        user.mustChangePassword = true;
        user.tokenVersion++;
        throttle.succeeded(user.email);
        return new UserWithPassword(row(user), temporary);
    }

    /** Only accounts nothing depends on can be removed; the others are disabled so their data stays reachable. */
    @Transactional
    public void delete(UUID id) {
        AppUser user = managed(id);
        if (AppUser.count("adminId", user.id) > 0) {
            throw new ConflictException("Ky administrator ka mësues. Çaktivizojeni llogarinë në vend që ta fshini.");
        }
        if (LiveSession.count("teacherId", user.id.toString()) > 0) {
            throw new ConflictException("Kjo llogari ka sesione të ruajtura. Çaktivizojeni në vend që ta fshini.");
        }
        user.delete();
    }

    // ---------- helpers ----------

    private LoginResponse signedIn(AppUser user) {
        AuthTokenService.Issued issued = tokens.issue(user);
        return new LoginResponse(issued.token(), issued.expiresAt(), Account.from(user));
    }

    private static boolean canSignIn(AppUser user) {
        if (!user.active) return false;
        if (user.adminId == null) return true;
        AppUser admin = AppUser.findById(user.adminId);
        return admin != null && admin.active;
    }

    private AppUser signedInUser() {
        AppUser user = AppUser.findById(accountId());
        if (user == null) throw new UnauthorizedException("Login required.");
        return user;
    }

    private UUID accountId() {
        if (!current.isAuthenticated()) throw new UnauthorizedException("Login required.");
        try {
            return UUID.fromString(current.id());
        } catch (IllegalArgumentException e) {
            throw new ForbiddenException("This identity has no local account.");
        }
    }

    /** The account when the caller manages it; anything else looks like it doesn't exist. */
    private AppUser managed(UUID id) {
        current.requireAdmin();
        AppUser user = AppUser.findById(id);
        boolean allowed = user != null && user.role != UserRole.SUPERADMIN
                && (current.isSuperAdmin() || accountId().equals(user.adminId));
        if (!allowed) throw new NotFoundException("Llogaria nuk u gjet.");
        return user;
    }

    private static String requireFreeEmail(String raw, UUID ownId) {
        String email = AppUser.normalizeEmail(raw);
        if (email.length() > 255 || !EMAIL.matcher(email).matches()) {
            throw new BadRequestException("Shkruani një email të vlefshëm.");
        }
        AppUser existing = AppUser.findByEmail(email);
        if (existing != null && !existing.id.equals(ownId)) {
            throw new ConflictException("Ky email ka tashmë një llogari.");
        }
        return email;
    }

    private static String requireName(String raw) {
        String name = blankToNull(raw);
        if (name == null) throw new BadRequestException("Shkruani emrin dhe mbiemrin.");
        return name;
    }

    private static String blankToNull(String s) {
        if (s == null || s.isBlank()) return null;
        String trimmed = s.trim();
        return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
    }

    private UserRow row(AppUser user) {
        return rows(List.of(user)).get(0);
    }

    private List<UserRow> rows(List<AppUser> users) {
        if (users.isEmpty()) return List.of();
        Map<UUID, AppUser> admins = AppUser.<AppUser>list("role", UserRole.ADMIN).stream()
                .collect(Collectors.toMap(a -> a.id, a -> a));
        Map<UUID, List<UUID>> teachersByAdmin = AppUser.<AppUser>list("role", UserRole.TEACHER).stream()
                .collect(Collectors.groupingBy(t -> t.adminId, Collectors.mapping(t -> t.id, Collectors.toList())));

        Set<String> ids = new HashSet<>();
        for (AppUser u : users) {
            ids.add(u.id.toString());
            teachersByAdmin.getOrDefault(u.id, List.of()).forEach(t -> ids.add(t.toString()));
        }
        Map<String, SessionTotals> totals = sessionTotals(ids);

        return users.stream().map(u -> {
            List<UUID> teachers = teachersByAdmin.getOrDefault(u.id, List.of());
            long sessions = 0;
            long minutes = 0;
            List<UUID> counted = new ArrayList<>(teachers);
            counted.add(u.id);
            for (UUID id : counted) {
                SessionTotals t = totals.getOrDefault(id.toString(), new SessionTotals(0, 0));
                sessions += t.sessions();
                minutes += t.minutes();
            }
            AppUser admin = u.adminId == null ? null : admins.get(u.adminId);
            return new UserRow(u.id, u.email, u.fullName, u.role.name(), u.institution,
                    u.adminId, admin == null ? null : admin.fullName, u.active, u.mustChangePassword,
                    u.createdAt, u.lastLoginAt, teachers.size(), sessions, minutes);
        }).toList();
    }

    private Map<String, SessionTotals> sessionTotals(Set<String> teacherIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> result = em.createNativeQuery("""
                select teacher_id, count(*),
                       coalesce(sum(extract(epoch from (coalesce(ended_at, now()) - started_at)) / 60)
                                filter (where started_at is not null), 0)
                from live_session where teacher_id in (:ids) group by teacher_id
                """).setParameter("ids", teacherIds).getResultList();
        Map<String, SessionTotals> out = new HashMap<>();
        for (Object[] r : result) {
            out.put((String) r[0], new SessionTotals(((Number) r[1]).longValue(), Math.round(((Number) r[2]).doubleValue())));
        }
        return out;
    }
}
