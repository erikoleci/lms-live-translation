package com.tili.livetranslation.security;

import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.AuthenticationRequest;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Set;

/**
 * Local/MVP authentication used while no Keycloak/OIDC provider is configured
 * (spec 10: "MVP: no integration necessary").
 *
 * When {@code zana.auth.dev-mode=true}, a request carrying {@code X-Zana-User: <id>} and
 * optionally {@code X-Zana-Roles: teacher,admin} is treated as that LMS user. The Vue
 * teacher/admin screens send these headers; student screens never do, so students stay
 * anonymous exactly like a QR join.
 *
 * Production: set {@code OIDC_ENABLED=true} and {@code ZANA_AUTH_DEV_MODE=false}; identities then
 * come only from Keycloak bearer tokens (roles "teacher"/"admin").
 */
@ApplicationScoped
public class DevHeaderAuthMechanism implements HttpAuthenticationMechanism {

    @ConfigProperty(name = "zana.auth.dev-mode", defaultValue = "true")
    boolean devMode;

    @Override
    public Uni<SecurityIdentity> authenticate(RoutingContext context, IdentityProviderManager identityProviderManager) {
        if (!devMode) {
            return Uni.createFrom().nullItem();
        }
        String user = context.request().getHeader("X-Zana-User");
        if (user == null || user.isBlank()) {
            return Uni.createFrom().nullItem();
        }
        QuarkusSecurityIdentity.Builder builder = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal(user.trim()))
                .setAnonymous(false);
        String rolesHeader = context.request().getHeader("X-Zana-Roles");
        if (rolesHeader == null || rolesHeader.isBlank()) {
            builder.addRole(Roles.TEACHER);
        } else {
            for (String r : rolesHeader.split(",")) {
                String role = r.trim().toLowerCase();
                if (role.equals(Roles.TEACHER) || role.equals(Roles.ADMIN)) builder.addRole(role);
            }
        }
        return Uni.createFrom().item(builder.build());
    }

    @Override
    public Uni<ChallengeData> getChallenge(RoutingContext context) {
        return Uni.createFrom().item(new ChallengeData(401, null, null));
    }

    @Override
    public Set<Class<? extends AuthenticationRequest>> getCredentialTypes() {
        return Set.of();
    }
}
