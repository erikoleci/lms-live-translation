package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.domain.UsageLog;
import com.tili.livetranslation.provider.support.ProviderConfigCache.ProviderSettings;
import com.tili.livetranslation.provider.support.ProviderCosts;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Logs provider usage without storing any audio or text (spec 11) and enforces
 * provider cost limits + per-session cost budget (spec 6.3 ProviderConfig.costLimit, spec 12).
 */
@ApplicationScoped
public class UsageService {

    private static final Logger LOG = Logger.getLogger(UsageService.class);

    @Inject
    AdminSettingsService settings;

    public void record(UUID sessionId, String providerCode, ProviderType type, long units,
                       boolean success, long latencyMs) {
        long cost = success ? ProviderCosts.estimateCents(providerCode, units) : 0;
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                UsageLog log = new UsageLog();
                log.sessionId = sessionId;
                log.providerCode = providerCode;
                log.providerType = type;
                log.units = units;
                log.costEstimateCents = cost;
                log.success = success;
                log.latencyMs = latencyMs;
                log.persist();
                if (sessionId != null && cost > 0) {
                    LiveSession.update("costSpentCents = costSpentCents + ?1 where id = ?2", cost, sessionId);
                }
            });
        } catch (Exception e) {
            LOG.warnf("Could not record usage for %s: %s", providerCode, e.getMessage());
        }
    }

    /** True when the provider may be called: monthly cost limit and session budget not exhausted. */
    public boolean withinLimits(ProviderSettings provider, UUID sessionId) {
        if (!ProviderCosts.isPaid(provider.providerCode())) return true;
        return QuarkusTransaction.joiningExisting().call(() -> {
            if (provider.costLimitCents() != null && provider.costLimitCents() > 0) {
                Instant monthStart = ZonedDateTime.now(ZoneOffset.UTC).withDayOfMonth(1)
                        .toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant();
                if (UsageLog.costSince(provider.providerCode(), provider.providerType(), monthStart)
                        >= provider.costLimitCents()) {
                    return false;
                }
            }
            if (sessionId != null) {
                long budget = settings.costBudgetPerSessionCents();
                LiveSession s = LiveSession.findById(sessionId);
                if (budget > 0 && s != null && s.costSpentCents >= budget) return false;
            }
            return true;
        });
    }
}
