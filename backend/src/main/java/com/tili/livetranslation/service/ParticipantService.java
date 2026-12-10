package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.*;
import com.tili.livetranslation.dto.JoinRequest;
import com.tili.livetranslation.dto.ParticipantUpdateRequest;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.exception.NotFoundException;
import com.tili.livetranslation.exception.SessionFullException;
import com.tili.livetranslation.exception.UnauthorizedException;
import com.tili.livetranslation.websocket.event.EventType;
import com.tili.livetranslation.websocket.event.WsEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import com.tili.livetranslation.exception.BadRequestException;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class ParticipantService {

    private static final long PREFS_CACHE_MS = 2_000;

    @Inject
    SessionService sessionService;

    @Inject
    SessionBroadcastService broadcastService;

    @Inject
    AdminSettingsService settings;

    @Inject
    LmsIntegrationService lms;

    /** Listener snapshot per session: who is connected, in which language, with audio/voice. */
    private record Listener(String language, boolean audio, String voice) {}

    private record CachedListeners(List<Listener> listeners, long loadedAt) {}

    private final Map<UUID, CachedListeners> listenerCache = new ConcurrentHashMap<>();

    @Transactional
    public LiveParticipant join(UUID sessionId, String authenticatedUserId, JoinRequest req) {
        LiveSession session = sessionService.getOrThrow(sessionId);

        if (session.accessMode == AccessMode.CLOSED) {
            if (authenticatedUserId == null) {
                throw new UnauthorizedException("This session requires an authenticated LMS user.");
            }
            if (!lms.isEnrolled(authenticatedUserId, session.courseId)) {
                throw new ForbiddenException("You are not enrolled in this session's course.");
            }
        }
        if (session.isTerminal()) {
            throw new ForbiddenException("This session is no longer accepting participants.");
        }
        if (!req.consentAccepted()) {
            throw new BadRequestException("Please accept the AI processing notice before joining.");
        }
        String lang = req.targetLanguage().toUpperCase();
        if (!isSelectable(session, lang)) {
            throw new BadRequestException("Language " + lang + " is not available.");
        }
        long joined = LiveParticipant.countActiveBySession(sessionId);
        if (joined >= session.maxParticipants) {
            throw new SessionFullException("Session has reached its maximum of "
                    + session.maxParticipants + " participants.");
        }

        LiveParticipant participant = new LiveParticipant();
        participant.sessionId = sessionId;
        participant.userId = authenticatedUserId;
        participant.anonymousName = authenticatedUserId == null
                ? (req.anonymousName() != null && !req.anonymousName().isBlank() ? req.anonymousName().trim() : "Guest")
                : req.anonymousName();
        participant.targetLanguage = lang;
        participant.audioEnabled = req.audioEnabled();
        participant.voiceCode = normalizeVoice(lang, req.voiceCode());
        participant.connectionStatus = ConnectionStatus.CONNECTED;
        participant.persist();
        listenerCache.remove(sessionId);

        broadcastCount(sessionId, EventType.PARTICIPANT_JOINED, participant.id);
        return participant;
    }

    @Transactional
    public List<LiveParticipant> list(UUID sessionId) {
        sessionService.getOrThrow(sessionId);
        return LiveParticipant.list("sessionId = ?1 order by joinedAt", sessionId);
    }

    @Transactional
    public LiveParticipant getOrThrow(UUID sessionId, UUID participantId) {
        LiveParticipant p = LiveParticipant.findById(participantId);
        if (p == null || !p.sessionId.equals(sessionId)) {
            throw new NotFoundException("Participant not found: " + participantId);
        }
        return p;
    }

    /** Spec 2: student can change language, audio and voice during the session. */
    @Transactional
    public LiveParticipant updatePreferences(UUID sessionId, UUID participantId, ParticipantUpdateRequest req) {
        LiveParticipant p = getOrThrow(sessionId, participantId);
        LiveSession session = sessionService.getOrThrow(sessionId);
        if (req.targetLanguage() != null) {
            String lang = req.targetLanguage().toUpperCase();
            if (!isSelectable(session, lang)) {
                throw new BadRequestException("Language " + lang + " is not available.");
            }
            p.targetLanguage = lang;
        }
        if (req.audioEnabled() != null) p.audioEnabled = req.audioEnabled();
        if (req.voiceCode() != null || req.targetLanguage() != null) {
            p.voiceCode = normalizeVoice(p.targetLanguage, req.voiceCode() != null ? req.voiceCode() : p.voiceCode);
        }
        listenerCache.remove(sessionId);
        return p;
    }

    @Transactional
    public void leave(UUID sessionId, UUID participantId) {
        LiveParticipant p = getOrThrow(sessionId, participantId);
        if (p.leftAt != null) return;
        p.connectionStatus = ConnectionStatus.DISCONNECTED;
        p.leftAt = Instant.now();
        listenerCache.remove(sessionId);
        broadcastCount(sessionId, EventType.PARTICIPANT_LEFT, participantId);
    }

    /** Called by StudentSocket when a participant's live connection opens/closes. */
    public void setConnected(UUID sessionId, UUID participantId, boolean connected) {
        boolean changed = QuarkusTransaction.requiringNew().call(() -> {
            LiveParticipant p = LiveParticipant.findById(participantId);
            if (p == null || !p.sessionId.equals(sessionId) || p.leftAt != null) return false;
            ConnectionStatus target = connected ? ConnectionStatus.CONNECTED : ConnectionStatus.DISCONNECTED;
            if (p.connectionStatus == target) return false;
            p.connectionStatus = target;
            return true;
        });
        if (changed) {
            listenerCache.remove(sessionId);
            broadcastCount(sessionId, connected ? EventType.PARTICIPANT_JOINED : EventType.PARTICIPANT_LEFT, participantId);
        }
    }

    /** Languages currently being read by connected participants. */
    public Set<String> requestedLanguages(UUID sessionId) {
        Set<String> out = new HashSet<>();
        for (Listener l : listeners(sessionId)) out.add(l.language());
        return out;
    }

    /** Voices requested by connected, audio-enabled participants for a language (spec 9). */
    public Set<String> requestedVoices(UUID sessionId, String language) {
        Set<String> out = new LinkedHashSet<>();
        for (Listener l : listeners(sessionId)) {
            if (l.audio() && language.equalsIgnoreCase(l.language())) out.add(normalizeVoice(language, l.voice()));
        }
        return out;
    }

    public long connectedCount(UUID sessionId) {
        return QuarkusTransaction.joiningExisting().call(() -> LiveParticipant.countActiveBySession(sessionId));
    }

    /** Voice codes are "<lang>-<gender>-<n>"; fall back to the language's first configured voice. */
    /** A participant may read in any enabled language (the session's source and declared targets included). */
    private boolean isSelectable(LiveSession session, String lang) {
        return session.selectableLanguages().contains(lang) || settings.enabledTargetLanguages().contains(lang);
    }

    public String normalizeVoice(String language, String voice) {
        String prefix = language.toLowerCase() + "-";
        if (voice != null && voice.toLowerCase().startsWith(prefix)) return voice.toLowerCase();
        List<String> voices = settings.voicesFor(language.toUpperCase());
        return voices.isEmpty() ? prefix + "female-1" : voices.get(0);
    }

    private List<Listener> listeners(UUID sessionId) {
        CachedListeners c = listenerCache.get(sessionId);
        if (c != null && System.currentTimeMillis() - c.loadedAt() < PREFS_CACHE_MS) return c.listeners();
        List<Listener> loaded = QuarkusTransaction.joiningExisting().call(() ->
                LiveParticipant.findActiveBySession(sessionId).stream()
                        .map(p -> new Listener(p.targetLanguage, p.audioEnabled, p.voiceCode)).toList());
        listenerCache.put(sessionId, new CachedListeners(loaded, System.currentTimeMillis()));
        return loaded;
    }

    private void broadcastCount(UUID sessionId, EventType type, UUID participantId) {
        long count = connectedCount(sessionId);
        broadcastService.broadcastToSession(sessionId, new WsEvent(type,
                Map.of("participantId", participantId.toString(), "participantCount", count)));
    }
}
