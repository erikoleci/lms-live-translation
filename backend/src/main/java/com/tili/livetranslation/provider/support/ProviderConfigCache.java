package com.tili.livetranslation.provider.support;

import com.tili.livetranslation.domain.ProviderConfig;
import com.tili.livetranslation.domain.ProviderType;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Immutable, briefly cached view of provider_config so provider calls made from
 * async/HTTP-client threads never need an open Hibernate session.
 * Invalidated whenever an admin edits a provider.
 */
@ApplicationScoped
public class ProviderConfigCache {

    private static final long TTL_MS = 5_000;

    public record ProviderSettings(
            UUID id, String providerCode, ProviderType providerType, int priority, boolean enabled,
            String credentialsRef, Set<String> supportedLanguages, List<String> supportedVoices,
            Long costLimitCents, int timeoutMs, String fallbackProviderCode, String displayName,
            String endpointUrl) {

        public boolean supportsLanguage(String lang) {
            return supportedLanguages.isEmpty() || lang == null || supportedLanguages.contains(lang.toUpperCase());
        }
    }

    private volatile List<ProviderSettings> snapshot;
    private volatile long loadedAt;

    public List<ProviderSettings> all() {
        List<ProviderSettings> s = snapshot;
        if (s == null || System.currentTimeMillis() - loadedAt > TTL_MS) {
            s = QuarkusTransaction.joiningExisting().call(() ->
                    ProviderConfig.<ProviderConfig>listAll().stream().map(ProviderConfigCache::toSettings).toList());
            snapshot = s;
            loadedAt = System.currentTimeMillis();
        }
        return s;
    }

    public List<ProviderSettings> enabledByType(ProviderType type) {
        return all().stream().filter(p -> p.providerType() == type && p.enabled())
                .sorted(Comparator.comparingInt(ProviderSettings::priority)).toList();
    }

    public Optional<ProviderSettings> find(String code, ProviderType type) {
        return all().stream().filter(p -> p.providerType() == type && p.providerCode().equals(code)).findFirst();
    }

    public void invalidate() {
        snapshot = null;
    }

    private static ProviderSettings toSettings(ProviderConfig c) {
        return new ProviderSettings(c.id, c.providerCode, c.providerType, c.priority, c.enabled, c.credentialsRef,
                csv(c.supportedLanguages).stream().map(String::toUpperCase).collect(Collectors.toSet()),
                csv(c.supportedVoices), c.costLimitCents, c.timeoutMs, c.fallbackProviderCode, c.displayName,
                c.endpointUrl);
    }

    private static List<String> csv(String v) {
        if (v == null || v.isBlank()) return List.of();
        return Arrays.stream(v.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }
}
