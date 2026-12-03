package com.tili.livetranslation.security;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.AdminSettingsService;
import com.tili.livetranslation.service.SessionService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.UUID;

/**
 * Who may read a transcript (spec 4.1 studentTranscriptDownloadEnabled, spec 11 "allow teacher/admin
 * to disable transcript export"): the owning teacher or an admin always; a student only with a valid
 * join token when the session and the admin both allow it.
 */
@ApplicationScoped
public class TranscriptAccess {

    @Inject
    SessionService sessionService;

    @Inject
    AdminSettingsService settings;

    @Inject
    CurrentUser user;

    @Inject
    WsTokenService tokens;

    public LiveSession require(UUID sessionId, String participantToken) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        if (user.ownsOrAdmin(session)) return session;
        boolean studentAllowed = session.studentTranscriptDownloadEnabled && settings.allowTranscriptExport()
                && tokens.verifyFor(participantToken, sessionId, Channel.STUDENT).isPresent();
        if (!studentAllowed) {
            throw new ForbiddenException("Transcript access is not enabled for this session.");
        }
        return session;
    }
}
