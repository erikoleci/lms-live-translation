package com.tili.livetranslation.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tili.livetranslation.domain.AppUser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Login tokens for staff ({@code Authorization: Bearer zt1.…}). Signed with the same secret as the
 * WebSocket tokens but under their own scope, so one kind can never be used as the other.
 */
@ApplicationScoped
public class AuthTokenService {

    public static final String PREFIX = "zt1.";
    private static final String SCOPE = "staff-login";

    public record Claims(UUID userId, int tokenVersion) {}

    public record Issued(String token, Instant expiresAt) {}

    @ConfigProperty(name = "zana.auth.token-ttl-hours", defaultValue = "168")
    long ttlHours;

    @Inject
    ObjectMapper mapper;

    @Inject
    WsTokenService signer;

    public Issued issue(AppUser user) {
        Instant expiresAt = Instant.now().plusSeconds(ttlHours * 3600);
        try {
            String payload = b64(mapper.writeValueAsBytes(Map.of(
                    "uid", user.id.toString(), "tv", user.tokenVersion, "exp", expiresAt.getEpochSecond())));
            return new Issued(PREFIX + payload + "." + b64(signer.signScoped(SCOPE, payload)), expiresAt);
        } catch (Exception e) {
            throw new IllegalStateException("Could not issue login token", e);
        }
    }

    public Optional<Claims> verify(String token) {
        if (token == null || !token.startsWith(PREFIX)) return Optional.empty();
        String body = token.substring(PREFIX.length());
        int dot = body.indexOf('.');
        if (dot <= 0) return Optional.empty();
        String payload = body.substring(0, dot);
        try {
            byte[] signature = Base64.getUrlDecoder().decode(body.substring(dot + 1));
            if (!MessageDigest.isEqual(signer.signScoped(SCOPE, payload), signature)) return Optional.empty();
            JsonNode node = mapper.readTree(Base64.getUrlDecoder().decode(payload));
            if (Instant.ofEpochSecond(node.path("exp").asLong()).isBefore(Instant.now())) return Optional.empty();
            return Optional.of(new Claims(UUID.fromString(node.path("uid").asText()), node.path("tv").asInt()));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
