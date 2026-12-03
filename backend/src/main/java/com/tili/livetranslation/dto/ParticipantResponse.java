package com.tili.livetranslation.dto;

import com.tili.livetranslation.domain.LiveParticipant;

import java.time.Instant;
import java.util.UUID;

/**
 * {@code joinToken} is only present in the response to the join call: it authorizes the student's
 * WebSocket, TTS audio downloads, preference updates and (if allowed) transcript download.
 */
public record ParticipantResponse(
        UUID id,
        UUID sessionId,
        String userId,
        String displayName,
        String targetLanguage,
        boolean audioEnabled,
        String voiceCode,
        String connectionStatus,
        Instant joinedAt,
        Instant leftAt,
        String joinToken
) {
    public static ParticipantResponse from(LiveParticipant p) {
        return from(p, null);
    }

    public static ParticipantResponse from(LiveParticipant p, String joinToken) {
        String displayName = p.anonymousName != null ? p.anonymousName : p.userId;
        return new ParticipantResponse(p.id, p.sessionId, p.userId, displayName, p.targetLanguage,
                p.audioEnabled, p.voiceCode, p.connectionStatus.name(), p.joinedAt, p.leftAt, joinToken);
    }
}
