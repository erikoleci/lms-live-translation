package com.tili.livetranslation.security;

import com.tili.livetranslation.exception.TooManyRequestsException;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Slows down password guessing: after 8 wrong passwords an e-mail waits 5 minutes. */
@ApplicationScoped
public class LoginThrottle {

    private static final int MAX_FAILURES = 8;
    private static final Duration WINDOW = Duration.ofMinutes(5);

    private record Failures(int count, Instant last) {
        boolean expired() {
            return last.plus(WINDOW).isBefore(Instant.now());
        }
    }

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();

    public void check(String email) {
        Failures f = failures.get(email);
        if (f != null && f.count() >= MAX_FAILURES && !f.expired()) {
            throw new TooManyRequestsException("Shumë përpjekje të gabuara. Provoni përsëri pas 5 minutash.");
        }
    }

    public void failed(String email) {
        if (failures.size() > 5_000) failures.values().removeIf(Failures::expired);
        failures.merge(email, new Failures(1, Instant.now()),
                (old, one) -> old.expired() ? one : new Failures(old.count() + 1, one.last()));
    }

    public void succeeded(String email) {
        failures.remove(email);
    }
}
