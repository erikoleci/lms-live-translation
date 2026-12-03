package com.tili.livetranslation.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** One provider call (STT/translation/TTS); feeds usage statistics and cost limits (spec 11, 12). */
@Entity
@Table(name = "usage_log")
public class UsageLog extends PanacheEntityBase {

    @Id
    @GeneratedValue
    public UUID id;

    @Column(name = "session_id")
    public UUID sessionId;

    @Column(name = "provider_code", nullable = false)
    public String providerCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false)
    public ProviderType providerType;

    /** Characters (translation/TTS) or milliseconds of audio (STT). */
    public Long units;

    @Column(name = "cost_estimate_cents")
    public Long costEstimateCents;

    @Column(nullable = false)
    public boolean success = true;

    @Column(name = "latency_ms")
    public Long latencyMs;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt = Instant.now();

    /** Sum of estimated cost for a provider since the given instant (monthly provider cost limit). */
    public static long costSince(String providerCode, ProviderType type, Instant since) {
        Long sum = getEntityManager().createQuery(
                        "select sum(u.costEstimateCents) from UsageLog u "
                                + "where u.providerCode = :code and u.providerType = :type and u.createdAt >= :since",
                        Long.class)
                .setParameter("code", providerCode)
                .setParameter("type", type)
                .setParameter("since", since)
                .getSingleResult();
        return sum == null ? 0L : sum;
    }
}
