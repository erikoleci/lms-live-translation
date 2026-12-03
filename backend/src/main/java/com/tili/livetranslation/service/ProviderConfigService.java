package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.ProviderConfig;
import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.dto.ProviderConfigRequest;
import com.tili.livetranslation.dto.ProviderConfigResponse;
import com.tili.livetranslation.exception.NotFoundException;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import com.tili.livetranslation.provider.support.ProviderCosts;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import com.tili.livetranslation.exception.BadRequestException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Admin CRUD for STT/Translation/TTS provider configuration (spec 6.1, 12;
 * acceptance criterion "Admin can switch provider configuration without code change").
 */
@ApplicationScoped
public class ProviderConfigService {

    @Inject
    ProviderConfigCache cache;

    @Inject
    ProviderRegistry registry;

    @Inject
    CredentialsResolver credentials;

    @Transactional
    public ProviderConfig create(ProviderConfigRequest req) {
        ProviderType type = parseType(req.providerType());
        if (ProviderConfig.findByCode(req.providerCode(), type) != null) {
            throw new BadRequestException("Provider " + req.providerCode() + " (" + type + ") already exists.");
        }
        ProviderConfig c = new ProviderConfig();
        c.providerCode = req.providerCode().trim().toUpperCase();
        c.providerType = type;
        apply(c, req);
        c.persist();
        cache.invalidate();
        return c;
    }

    @Transactional
    public List<ProviderConfig> listAll() {
        return ProviderConfig.list("order by providerType, priority");
    }

    @Transactional
    public ProviderConfig getOrThrow(UUID id) {
        ProviderConfig c = ProviderConfig.findById(id);
        if (c == null) throw new NotFoundException("Provider config not found: " + id);
        return c;
    }

    /** PATCH semantics: only fields present in the request are changed. */
    @Transactional
    public ProviderConfig update(UUID id, ProviderConfigRequest req) {
        ProviderConfig c = getOrThrow(id);
        apply(c, req);
        c.updatedAt = Instant.now();
        cache.invalidate();
        return c;
    }

    @Transactional
    public void disable(UUID id, boolean hardDelete) {
        ProviderConfig c = getOrThrow(id);
        if (hardDelete) {
            c.delete();
        } else {
            c.enabled = false;
            c.updatedAt = Instant.now();
        }
        cache.invalidate();
    }

    public ProviderConfigResponse toResponse(ProviderConfig c) {
        return ProviderConfigResponse.from(c,
                registry.isImplemented(c.providerCode, c.providerType),
                credentials.isConfigured(c.credentialsRef),
                ProviderCosts.isPaid(c.providerCode));
    }

    private void apply(ProviderConfig c, ProviderConfigRequest req) {
        if (req.priority() != null) c.priority = req.priority();
        if (req.enabled() != null) c.enabled = req.enabled();
        if (req.credentialsRef() != null) c.credentialsRef = blankToNull(req.credentialsRef());
        if (req.supportedLanguages() != null) c.supportedLanguages = String.join(",", req.supportedLanguages());
        if (req.supportedVoices() != null) c.supportedVoices = String.join(",", req.supportedVoices());
        if (req.costLimitCents() != null) c.costLimitCents = req.costLimitCents() < 0 ? null : req.costLimitCents();
        if (req.timeoutMs() != null) c.timeoutMs = Math.max(500, req.timeoutMs());
        if (req.fallbackProviderCode() != null) c.fallbackProviderCode = blankToNull(req.fallbackProviderCode());
        if (req.displayName() != null) c.displayName = blankToNull(req.displayName());
        if (req.endpointUrl() != null) c.endpointUrl = blankToNull(req.endpointUrl());
        if (c.fallbackProviderCode != null && c.fallbackProviderCode.equals(c.providerCode)) {
            throw new BadRequestException("A provider cannot be its own fallback.");
        }
    }

    private static ProviderType parseType(String type) {
        try {
            return ProviderType.valueOf(type.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("providerType must be STT, TRANSLATION or TTS");
        }
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
