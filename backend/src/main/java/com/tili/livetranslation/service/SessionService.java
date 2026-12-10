package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.*;
import com.tili.livetranslation.dto.*;
import com.tili.livetranslation.exception.*;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import com.tili.livetranslation.exception.BadRequestException;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@ApplicationScoped
public class SessionService {

    private static final String JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final SecureRandom RANDOM = new SecureRandom();

    @ConfigProperty(name = "zana.session.default-expiry-minutes-inactive", defaultValue = "120")
    int inactivityMinutes;

    @Inject
    SessionBroadcastService broadcastService;

    @Inject
    AdminSettingsService settings;

    @Inject
    Event<SessionStateChanged> stateChangedEvent;

    @Transactional
    public LiveSession createSession(String teacherId, CreateSessionRequest req) {
        boolean auto = isAuto(req.sourceLanguage()) || req.autoDetectSource();
        String source = auto ? defaultSource() : req.sourceLanguage().toUpperCase();
        if (!auto && !settings.enabledSourceLanguages().contains(source)) {
            throw new BadRequestException("Source language " + source + " is not enabled by the administrator.");
        }
        List<String> targets = normalizeTargets(req.targetLanguages());

        LiveSession session = new LiveSession();
        session.title = req.title().trim();
        session.teacherId = teacherId;
        session.courseId = req.courseId();
        session.sourceLanguage = source;
        session.autoDetectSource = auto;
        session.targetLanguages = String.join(",", targets);
        session.accessMode = req.accessMode() != null ? AccessMode.valueOf(req.accessMode().toUpperCase()) : AccessMode.OPEN;
        session.recordingEnabled = Boolean.TRUE.equals(req.recordingEnabled()) && settings.allowRecording();
        session.studentTranscriptDownloadEnabled = Boolean.TRUE.equals(req.studentTranscriptDownloadEnabled())
                && settings.allowTranscriptExport();
        session.transcriptStorageEnabled = !Boolean.FALSE.equals(req.transcriptStorageEnabled()) && settings.storeTranscripts();
        int cap = settings.maxParticipantsPerSession();
        session.maxParticipants = Math.min(req.maxParticipants() != null && req.maxParticipants() > 0
                ? req.maxParticipants() : cap, cap);
        session.status = SessionState.CREATED;
        session.joinCode = generateUniqueJoinCode();
        session.expiresAt = Instant.now().plus(inactivityMinutes, ChronoUnit.MINUTES);
        session.persist();
        return session;
    }

    @Transactional
    public LiveSession getOrThrow(UUID sessionId) {
        LiveSession session = LiveSession.findById(sessionId);
        if (session == null) {
            throw new NotFoundException("Session not found: " + sessionId);
        }
        return session;
    }

    @Transactional
    public LiveSession getByJoinCodeOrThrow(String joinCode) {
        LiveSession session = LiveSession.findByJoinCode(joinCode.trim().toUpperCase());
        if (session == null) {
            throw new NotFoundException("No session for join code: " + joinCode);
        }
        return session;
    }

    /** Spec 6.1: update configurable session fields before or during the session. */
    @Transactional
    public LiveSession updateSession(UUID sessionId, SessionUpdateRequest req) {
        LiveSession session = getOrThrow(sessionId);
        if (session.isTerminal()) {
            throw new InvalidStateTransitionException("Session already " + session.status + "; it can no longer be changed.");
        }
        if (req.title() != null && !req.title().isBlank()) session.title = req.title().trim();
        if (req.targetLanguages() != null) session.targetLanguages = String.join(",", normalizeTargets(req.targetLanguages()));
        if (req.sourceLanguage() != null) {
            if (isAuto(req.sourceLanguage())) {
                session.autoDetectSource = true;
                session.sourceLanguage = defaultSource();
            } else {
                String source = req.sourceLanguage().toUpperCase();
                if (!settings.enabledSourceLanguages().contains(source)) {
                    throw new BadRequestException("Source language " + source + " is not enabled.");
                }
                session.sourceLanguage = source;
                session.autoDetectSource = false;
            }
        }
        if (req.autoDetectSource() != null) session.autoDetectSource = req.autoDetectSource();
        if (req.accessMode() != null) session.accessMode = AccessMode.valueOf(req.accessMode().toUpperCase());
        if (req.recordingEnabled() != null) session.recordingEnabled = req.recordingEnabled() && settings.allowRecording();
        if (req.studentTranscriptDownloadEnabled() != null) {
            session.studentTranscriptDownloadEnabled = req.studentTranscriptDownloadEnabled() && settings.allowTranscriptExport();
        }
        if (req.transcriptStorageEnabled() != null) {
            session.transcriptStorageEnabled = req.transcriptStorageEnabled() && settings.storeTranscripts();
        }
        if (req.maxParticipants() != null && req.maxParticipants() > 0) {
            session.maxParticipants = Math.min(req.maxParticipants(), settings.maxParticipantsPerSession());
        }
        broadcastService.broadcastToSession(sessionId, new WsEvent(EventType.SESSION_STATUS_CHANGED, statusPayload(session)));
        return session;
    }

    @Transactional
    public void deleteSession(UUID sessionId) {
        LiveSession session = getOrThrow(sessionId);
        if (session.status == SessionState.ACTIVE || session.status == SessionState.PAUSED) {
            throw new InvalidStateTransitionException("Cannot delete a running session; end it first.");
        }
        SessionState previous = session.status;
        if (!session.isTerminal()) {
            session.status = SessionState.ENDED;
            stateChangedEvent.fire(new SessionStateChanged(sessionId, previous, SessionState.ENDED));
        }
        session.delete();
    }

    /**
     * Validated state transition (spec 6.1 PATCH /state) + SESSION_STATUS_CHANGED broadcast (spec 6.2)
     * + CDI event so the audio pipeline, transcript finalizer and sockets can react.
     */
    @Transactional
    public LiveSession changeState(UUID sessionId, SessionState target) {
        LiveSession session = getOrThrow(sessionId);
        if (session.status == target) return session; // idempotent
        if (!session.status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(
                    "Cannot transition session from " + session.status + " to " + target);
        }
        SessionState previous = session.status;
        session.status = target;
        Instant now = Instant.now();
        switch (target) {
            case ACTIVE -> {
                if (session.startedAt == null) session.startedAt = now;
                session.lastActivityAt = now;
                session.expiresAt = null;
            }
            case ENDED, FAILED, EXPIRED -> session.endedAt = now;
            default -> { /* no timestamp side effect */ }
        }
        broadcastService.broadcastToSession(sessionId, new WsEvent(EventType.SESSION_STATUS_CHANGED, statusPayload(session)));
        stateChangedEvent.fire(new SessionStateChanged(sessionId, previous, target));
        return session;
    }

    public Map<String, Object> statusPayload(LiveSession session) {
        Map<String, Object> p = new HashMap<>();
        p.put("status", session.status.name());
        p.put("title", session.title);
        p.put("sourceLanguage", session.sourceLanguage);
        p.put("targetLanguages", session.targetLanguageList());
        p.put("startedAt", session.startedAt == null ? null : session.startedAt.toString());
        p.put("endedAt", session.endedAt == null ? null : session.endedAt.toString());
        p.put("studentTranscriptDownloadEnabled", session.studentTranscriptDownloadEnabled);
        return p;
    }

    @Transactional
    public long activeParticipantCount(UUID sessionId) {
        return LiveParticipant.countActiveBySession(sessionId);
    }

    /** Targets are optional: when empty, students may pick any enabled language and switch anytime. */
    private List<String> normalizeTargets(List<String> requested) {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        Set<String> enabled = settings.enabledTargetLanguages();
        List<String> out = requested.stream().map(String::toUpperCase).distinct().toList();
        for (String l : out) {
            if (!enabled.contains(l)) throw new BadRequestException("Target language " + l + " is not enabled.");
        }
        return out;
    }

    private static boolean isAuto(String code) {
        return code == null || code.isBlank() || code.equalsIgnoreCase("AUTO");
    }

    private String defaultSource() {
        return settings.enabledSourceLanguages().stream().findFirst().orElse("EN");
    }

    private String generateUniqueJoinCode() {
        String code;
        do {
            code = randomJoinCode();
        } while (LiveSession.findByJoinCode(code) != null);
        return code;
    }

    private String randomJoinCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(JOIN_CODE_ALPHABET.charAt(RANDOM.nextInt(JOIN_CODE_ALPHABET.length())));
        }
        return sb.toString();
    }
}
