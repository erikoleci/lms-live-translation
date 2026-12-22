package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.AppUser;
import com.tili.livetranslation.domain.UserRole;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.Optional;

/**
 * Ready-to-use accounts for trying the platform, from ZANA_DEMO_ACCOUNTS:
 * {@code ROLE|email|full name|password hash} separated by {@code ;}. A teacher belongs to the admin listed
 * before it. Only hashes (PasswordHasher format) are accepted, so no password sits in the configuration.
 * Existing accounts are never changed. Leave the variable empty once real people use the platform.
 */
@ApplicationScoped
public class DemoAccounts {

    private static final Logger LOG = Logger.getLogger(DemoAccounts.class);

    @ConfigProperty(name = "zana.demo.accounts")
    Optional<String> accounts;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        AppUser admin = null;
        for (String entry : accounts.orElse("").split(";")) {
            if (entry.isBlank()) continue;
            String[] parts = entry.trim().split("\\|");
            if (parts.length != 4 || !parts[3].startsWith("pbkdf2$")) {
                LOG.error("Skipping a malformed entry in ZANA_DEMO_ACCOUNTS.");
                continue;
            }
            UserRole role = UserRole.valueOf(parts[0].trim());
            AppUser user = AppUser.findByEmail(parts[1]);
            if (user == null) {
                if (role == UserRole.TEACHER && admin == null) {
                    LOG.error("A demo teacher needs a demo admin listed before it.");
                    continue;
                }
                user = new AppUser();
                user.email = AppUser.normalizeEmail(parts[1]);
                user.fullName = parts[2].trim();
                user.role = role;
                user.passwordHash = parts[3].trim();
                user.mustChangePassword = false;
                user.institution = role == UserRole.SUPERADMIN ? null : "Institucioni i provës";
                user.adminId = role == UserRole.TEACHER ? admin.id : null;
                user.persist();
                LOG.warnf("Demo account created (%s). Disable it before real use.", role);
            }
            if (user.role == UserRole.ADMIN) admin = user;
        }
    }
}
