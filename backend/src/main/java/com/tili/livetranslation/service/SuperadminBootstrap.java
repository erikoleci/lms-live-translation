package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.AppUser;
import com.tili.livetranslation.domain.UserRole;
import com.tili.livetranslation.security.PasswordHasher;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.Optional;

/** Creates the first superadmin from the environment. An existing account is only touched with reset=true. */
@ApplicationScoped
public class SuperadminBootstrap {

    private static final Logger LOG = Logger.getLogger(SuperadminBootstrap.class);

    @ConfigProperty(name = "zana.superadmin.email")
    Optional<String> email;

    @ConfigProperty(name = "zana.superadmin.password")
    Optional<String> password;

    @ConfigProperty(name = "zana.superadmin.reset", defaultValue = "false")
    boolean reset;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        String address = AppUser.normalizeEmail(email.orElse(""));
        String secret = password.orElse("");
        if (address.isEmpty() || secret.isEmpty()) {
            if (AppUser.count("role", UserRole.SUPERADMIN) == 0) {
                LOG.warn("No superadmin exists. Set ZANA_SUPERADMIN_EMAIL and ZANA_SUPERADMIN_PASSWORD, then restart.");
            }
            return;
        }
        if (secret.length() < AccountService.MIN_PASSWORD_LENGTH) {
            LOG.errorf("ZANA_SUPERADMIN_PASSWORD must have at least %d characters; superadmin not created.",
                    AccountService.MIN_PASSWORD_LENGTH);
            return;
        }
        AppUser user = AppUser.findByEmail(address);
        if (user != null && (!reset || user.role != UserRole.SUPERADMIN)) return;
        if (user == null) {
            user = new AppUser();
            user.email = address;
            user.fullName = "Superadmin";
            user.role = UserRole.SUPERADMIN;
        }
        user.passwordHash = PasswordHasher.hash(secret);
        user.mustChangePassword = true;
        user.active = true;
        user.tokenVersion++;
        user.persist();
        LOG.info("Superadmin account is ready; the password must be changed at first login.");
    }
}
