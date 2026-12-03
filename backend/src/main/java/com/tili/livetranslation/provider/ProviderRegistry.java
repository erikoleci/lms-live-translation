package com.tili.livetranslation.provider;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.support.CredentialsResolver;
import com.tili.livetranslation.provider.support.ProviderConfigCache;
import com.tili.livetranslation.provider.support.ProviderConfigCache.ProviderSettings;
import com.tili.livetranslation.service.UsageService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Resolves STT/Translation/TTS implementations from provider_config (priority + enabled)
 * and executes calls with automatic fallback (spec 6.3):
 * primary STT fails -> fallback STT, primary translation fails -> fallback translation,
 * primary TTS fails -> fallback TTS (and, if all fail, the caller disables audio but keeps captions).
 *
 * Chain order: highest-priority enabled provider, then its fallbackProviderCode chain,
 * then the remaining enabled providers by priority. Providers without credentials, without
 * support for the requested language, or over their cost limit are skipped.
 */
@ApplicationScoped
public class ProviderRegistry {

    private static final Logger LOG = Logger.getLogger(ProviderRegistry.class);

    public record Candidate<T>(T provider, ProviderSettings settings) {}

    @Inject
    Instance<SpeechToTextProvider> sttProviders;

    @Inject
    Instance<TranslationProvider> translationProviders;

    @Inject
    Instance<TextToSpeechProvider> ttsProviders;

    @Inject
    ProviderConfigCache configCache;

    @Inject
    CredentialsResolver credentials;

    @Inject
    UsageService usage;

    /** Circuit breaker: after 3 consecutive failures a provider is moved to the end of the chain for 60 s. */
    private static final int BREAKER_THRESHOLD = 3;
    private static final long BREAKER_COOLDOWN_MS = 60_000;

    private record Health(int consecutiveFailures, long openUntil) {}

    private final Map<String, Health> health = new java.util.concurrent.ConcurrentHashMap<>();

    // ---------- chains ----------

    public List<Candidate<TranslationProvider>> translationChain(UUID sessionId, String targetLanguage) {
        return chain(ProviderType.TRANSLATION, translationProviders, TranslationProvider::code, sessionId, targetLanguage);
    }

    public List<Candidate<TextToSpeechProvider>> ttsChain(UUID sessionId, String language) {
        return chain(ProviderType.TTS, ttsProviders, TextToSpeechProvider::code, sessionId, language);
    }

    public List<Candidate<SpeechToTextProvider>> sttChain(UUID sessionId, String language) {
        return chain(ProviderType.STT, sttProviders, SpeechToTextProvider::code, sessionId, language);
    }

    /** Batch transcribers to try after {@code failedCode} for the same utterance. */
    public List<Candidate<BatchTranscriber>> sttFallbacksAfter(String failedCode, UUID sessionId, String language) {
        List<Candidate<BatchTranscriber>> out = new ArrayList<>();
        boolean seen = false;
        for (Candidate<SpeechToTextProvider> c : sttChain(sessionId, language)) {
            if (c.settings().providerCode().equals(failedCode)) {
                seen = true;
                continue;
            }
            if (seen && c.provider() instanceof BatchTranscriber bt) out.add(new Candidate<>(bt, c.settings()));
        }
        return out;
    }

    /** True when at least one usable server-side provider of this type exists. */
    public boolean hasUsable(ProviderType type) {
        return switch (type) {
            case STT -> !sttChain(null, null).isEmpty();
            case TRANSLATION -> !translationChain(null, null).isEmpty();
            case TTS -> !ttsChain(null, null).isEmpty();
        };
    }

    public boolean isImplemented(String code, ProviderType type) {
        return switch (type) {
            case STT -> beanFor(sttProviders, SpeechToTextProvider::code, code).isPresent();
            case TRANSLATION -> beanFor(translationProviders, TranslationProvider::code, code).isPresent();
            case TTS -> beanFor(ttsProviders, TextToSpeechProvider::code, code).isPresent();
        };
    }

    // ---------- execution with fallback ----------

    /**
     * Calls each candidate in order until one succeeds. Every attempt is logged to usage_log
     * (units = characters or ms of audio). Fails with NoProviderAvailableException when the
     * chain is empty or exhausted.
     */
    public <T, R> CompletableFuture<R> execute(ProviderType type, List<Candidate<T>> chain, UUID sessionId,
                                               long units, Function<T, CompletionStage<R>> call) {
        CompletableFuture<R> result = new CompletableFuture<>();
        attempt(type, chain, 0, sessionId, units, call, result, null);
        return result;
    }

    private <T, R> void attempt(ProviderType type, List<Candidate<T>> chain, int index, UUID sessionId, long units,
                                Function<T, CompletionStage<R>> call, CompletableFuture<R> result, Throwable lastError) {
        if (index >= chain.size()) {
            result.completeExceptionally(new NoProviderAvailableException(
                    "No " + type + " provider succeeded" + (lastError != null ? ": " + lastError.getMessage() : ""),
                    lastError));
            return;
        }
        Candidate<T> candidate = chain.get(index);
        String code = candidate.settings().providerCode();
        long started = System.currentTimeMillis();
        CompletableFuture<R> future;
        try {
            future = call.apply(candidate.provider()).toCompletableFuture()
                    .orTimeout(Math.max(1000, candidate.settings().timeoutMs()), TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            future = CompletableFuture.failedFuture(e);
        }
        future.whenComplete((value, error) -> {
            long latency = System.currentTimeMillis() - started;
            if (error == null && value != null) {
                health.remove(type + ":" + code);
                usage.record(sessionId, code, type, units, true, latency);
                result.complete(value);
            } else {
                health.compute(type + ":" + code, (k, h) -> {
                    int failures = h == null ? 1 : h.consecutiveFailures() + 1;
                    long openUntil = failures >= BREAKER_THRESHOLD ? System.currentTimeMillis() + BREAKER_COOLDOWN_MS : 0;
                    return new Health(failures, openUntil);
                });
                Throwable cause = error != null ? unwrap(error) : new IllegalStateException("empty result");
                LOG.warnf("%s provider %s failed (%s) -> trying fallback", type, code, cause.toString());
                usage.record(sessionId, code, type, units, false, latency);
                attempt(type, chain, index + 1, sessionId, units, call, result, cause);
            }
        });
    }

    // ---------- internals ----------

    private <T> List<Candidate<T>> chain(ProviderType type, Instance<T> beans, Function<T, String> codeFn,
                                         UUID sessionId, String language) {
        List<ProviderSettings> enabled = configCache.enabledByType(type);
        Map<String, ProviderSettings> byCode = new HashMap<>();
        enabled.forEach(p -> byCode.put(p.providerCode(), p));

        LinkedHashSet<String> ordered = new LinkedHashSet<>();
        for (ProviderSettings p : enabled) {
            String code = p.providerCode();
            while (code != null && byCode.containsKey(code) && ordered.add(code)) {
                code = byCode.get(code).fallbackProviderCode();
            }
        }

        List<Candidate<T>> out = new ArrayList<>();
        for (String code : ordered) {
            ProviderSettings s = byCode.get(code);
            if (!s.supportsLanguage(language)) continue;
            if (!credentials.isConfigured(s.credentialsRef())) continue;
            Optional<T> bean = beanFor(beans, codeFn, code);
            if (bean.isEmpty()) continue;
            if (!usage.withinLimits(s, sessionId)) {
                LOG.debugf("Skipping %s: cost limit/budget reached", code);
                continue;
            }
            out.add(new Candidate<>(bean.get(), s));
        }
        // providers whose breaker is open go last: still a last resort, but no longer slow down every call
        long now = System.currentTimeMillis();
        List<Candidate<T>> healthy = new ArrayList<>();
        List<Candidate<T>> cooling = new ArrayList<>();
        for (Candidate<T> c : out) {
            Health h = health.get(type + ":" + c.settings().providerCode());
            if (h != null && h.openUntil() > now) cooling.add(c);
            else healthy.add(c);
        }
        healthy.addAll(cooling);
        return healthy;
    }

    private static <T> Optional<T> beanFor(Instance<T> beans, Function<T, String> codeFn, String code) {
        for (T candidate : beans) {
            if (codeFn.apply(candidate).equals(code)) return Optional.of(candidate);
        }
        return Optional.empty();
    }

    private static Throwable unwrap(Throwable t) {
        while ((t instanceof java.util.concurrent.CompletionException
                || t instanceof java.util.concurrent.ExecutionException) && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }
}
