package com.tili.livetranslation.security;

import io.agroal.api.AgroalDataSource;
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
import jakarta.inject.Inject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;

/**
 * Turns a login token into the current user. The account is read from the database on every request, so
 * disabling an account (or its admin) and resetting a password take effect immediately.
 * Bearer tokens of any other kind are left to OIDC.
 */
@ApplicationScoped
public class LoginTokenAuthMechanism implements HttpAuthenticationMechanism {

    static final String MUST_CHANGE_PASSWORD = "mustChangePassword";

    private static final String ACCOUNT_SQL = """
            select u.role, u.must_change_password
              from app_user u left join app_user a on a.id = u.admin_id
             where u.id = ? and u.token_version = ? and u.active and coalesce(a.active, true)
            """;

    @Inject
    AuthTokenService tokens;

    @Inject
    AgroalDataSource dataSource;

    @Override
    public Uni<SecurityIdentity> authenticate(RoutingContext context, IdentityProviderManager identityProviderManager) {
        String header = context.request().getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer " + AuthTokenService.PREFIX)) {
            return Uni.createFrom().nullItem();
        }
        Optional<AuthTokenService.Claims> claims = tokens.verify(header.substring("Bearer ".length()));
        if (claims.isEmpty()) {
            return Uni.createFrom().nullItem(); // anonymous: protected endpoints answer 401
        }
        return Uni.createFrom().completionStage(() -> context.vertx()
                .executeBlocking(() -> loadIdentity(claims.get()), false).toCompletionStage());
    }

    private SecurityIdentity loadIdentity(AuthTokenService.Claims claims) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(ACCOUNT_SQL)) {
            statement.setObject(1, claims.userId());
            statement.setInt(2, claims.tokenVersion());
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return null;
                boolean mustChange = row.getBoolean(2);
                QuarkusSecurityIdentity.Builder identity = QuarkusSecurityIdentity.builder()
                        .setPrincipal(new QuarkusPrincipal(claims.userId().toString()))
                        .addAttribute(MUST_CHANGE_PASSWORD, mustChange)
                        .setAnonymous(false);
                // No role until the one-time password is replaced: only /api/auth/* works.
                if (!mustChange) identity.addRole(row.getString(1).toLowerCase());
                return identity.build();
            }
        }
    }

    @Override
    public int getPriority() {
        return HttpAuthenticationMechanism.DEFAULT_PRIORITY + 100; // before OIDC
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
