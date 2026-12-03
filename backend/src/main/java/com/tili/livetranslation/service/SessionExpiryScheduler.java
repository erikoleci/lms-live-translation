package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.SessionState;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Spec 4.1 "Expire inactive sessions automatically" + spec 12 "session max duration".
 */
@ApplicationScoped
public class SessionExpiryScheduler {

    private static final Logger LOG = Logger.getLogger(SessionExpiryScheduler.class);

    @Inject
    SessionService sessionService;

    @Inject
    AdminSettingsService settings;

    @ConfigProperty(name = "zana.session.default-expiry-minutes-inactive", defaultValue = "120")
    int inactivityMinutes;

    @Scheduled(every = "60s", delayed = "30s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        Instant now = Instant.now();
        Instant inactiveCutoff = now.minus(inactivityMinutes, ChronoUnit.MINUTES);
        Instant durationCutoff = now.minus(settings.sessionMaxDurationMinutes(), ChronoUnit.MINUTES);

        List<UUID> notStarted = ids(() -> LiveSession.findNotStartedBefore(inactiveCutoff));
        List<UUID> idle = ids(() -> LiveSession.findRunningInactiveSince(inactiveCutoff));
        List<UUID> tooLong = ids(() -> LiveSession.findRunningStartedBefore(durationCutoff));

        notStarted.forEach(id -> transition(id, SessionState.EXPIRED));
        idle.forEach(id -> transition(id, SessionState.EXPIRED));
        tooLong.stream().filter(id -> !idle.contains(id)).forEach(id -> transition(id, SessionState.ENDED));
    }

    private List<UUID> ids(java.util.function.Supplier<List<LiveSession>> query) {
        return QuarkusTransaction.requiringNew().call(() -> query.get().stream().map(s -> s.id).toList());
    }

    private void transition(UUID id, SessionState target) {
        try {
            sessionService.changeState(id, target);
            LOG.infof("Session %s -> %s (automatic)", id, target);
        } catch (Exception e) {
            LOG.warnf("Automatic transition of %s to %s failed: %s", id, target, e.getMessage());
        }
    }
}
