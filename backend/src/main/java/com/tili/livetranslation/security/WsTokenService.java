package com.tili.livetranslation.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Short-lived, HMAC-signed tokens (spec 11: "Use short-lived join tokens").
 *
 * Browsers cannot send headers on WebSocket handshakes or &lt;audio src&gt; requests,
 * so these tokens are passed as {@code ?token=} and checked by the sockets and the
 * TTS audio endpoint. Each token is bound to one session and one channel role.
 */
@ApplicationScoped
public class WsTokenService {

    public enum Channel { STUDENT, TEACHER, ADMIN }

    public record TokenClaims(UUID sessionId, String subject, Channel channel, Instant expiresAt) {}

    @ConfigProperty(name = "zana.security.token-secret")
    Optional<String> configuredSecret;

    @ConfigProperty(name = "zana.session.join-token-ttl-minutes", defaultValue = "240")
    long ttlMinutes;

    @Inject
    ObjectMapper mapper;

    private volatile byte[] secret;

    public String issue(UUID sessionId, String subject, Channel channel) {
        try {
            Map<String, Object> claims = Map.of(
                    "sid", sessionId.toString(),
                    "sub", subject == null ? "" : subject,
                    "ch", channel.name(),
                    "exp", Instant.now().plusSeconds(ttlMinutes * 60).getEpochSecond());
            String payload = b64(mapper.writeValueAsBytes(claims));
            return payload + "." + b64(sign(payload));
        } catch (Exception e) {
            throw new IllegalStateException("Could not issue token", e);
        }
    }

    public Optional<TokenClaims> verify(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        int dot = token.indexOf('.');
        if (dot <= 0) return Optional.empty();
        String payload = token.substring(0, dot);
        String sig = token.substring(dot + 1);
        try {
            byte[] expected = sign(payload);
            if (!MessageDigest.isEqual(expected, Base64.getUrlDecoder().decode(sig))) return Optional.empty();
            JsonNode node = mapper.readTree(Base64.getUrlDecoder().decode(payload));
            Instant exp = Instant.ofEpochSecond(node.path("exp").asLong());
            if (exp.isBefore(Instant.now())) return Optional.empty();
            return Optional.of(new TokenClaims(
                    UUID.fromString(node.path("sid").asText()),
                    node.path("sub").asText(),
                    Channel.valueOf(node.path("ch").asText()),
                    exp));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** Valid token for this session with one of the allowed channels. */
    public Optional<TokenClaims> verifyFor(String token, UUID sessionId, Channel... allowed) {
        return verify(token).filter(c -> c.sessionId().equals(sessionId)).filter(c -> {
            for (Channel ch : allowed) if (ch == c.channel()) return true;
            return false;
        });
    }

    /** Signature for another kind of token; the scope keeps it from ever verifying as a WebSocket token. */
    byte[] signScoped(String scope, String payload) throws Exception {
        return sign(scope + ":" + payload);
    }

    private byte[] sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret(), "HmacSHA256"));
        return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] secret() {
        if (secret == null) {
            synchronized (this) {
                if (secret == null) {
                    secret = configuredSecret.filter(s -> !s.isBlank())
                            .map(s -> s.getBytes(StandardCharsets.UTF_8))
                            .orElseGet(() -> {
                                byte[] random = new byte[32];
                                new SecureRandom().nextBytes(random);
                                return random;
                            });
                }
            }
        }
        return secret;
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
