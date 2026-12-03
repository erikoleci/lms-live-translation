package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;
import com.tili.livetranslation.dto.TranscriptSegmentDto;
import com.tili.livetranslation.dto.TranslationSegmentDto;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.AdminSettingsService;
import com.tili.livetranslation.service.SessionService;
import com.tili.livetranslation.service.TranscriptExportService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/**
 * Spec 6.1 "Transcript". The owning teacher/admin can always read; students only when the
 * session allows student transcript download (and the admin allows export), using their join
 * token ({@code X-Participant-Token} header or {@code ?token=} for direct downloads).
 */
@Path("/api/sessions")
public class TranscriptResource {

    @Inject
    SessionService sessionService;

    @Inject
    TranscriptExportService exportService;

    @Inject
    AdminSettingsService settings;

    @Inject
    CurrentUser user;

    @Inject
    WsTokenService tokens;

    /**
     * Full transcript with translations as JSON, or a downloadable file with
     * {@code ?format=txt|srt|vtt} (optionally {@code &language=EN} for one translation).
     */
    @GET
    @Path("/{sessionId}/transcript")
    @Produces({MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN})
    @Transactional
    public Response transcript(@PathParam("sessionId") UUID sessionId,
                               @QueryParam("format") String format,
                               @QueryParam("language") String language,
                               @QueryParam("token") String queryToken,
                               @HeaderParam("X-Participant-Token") String headerToken) {
        LiveSession session = requireAccess(sessionId, headerToken != null ? headerToken : queryToken);
        if (format == null || format.isBlank() || format.equalsIgnoreCase("json")) {
            return Response.ok(exportService.segmentsWithTranslations(sessionId), MediaType.APPLICATION_JSON).build();
        }
        TranscriptExportService.Export export = exportService.export(session, format, language);
        return Response.ok(export.content(), export.mediaType())
                .header("Content-Disposition", "attachment; filename=\"" + export.filename() + "\"")
                .build();
    }

    @GET
    @Path("/{sessionId}/transcript/segments")
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public List<TranscriptSegmentDto> segments(@PathParam("sessionId") UUID sessionId,
                                               @QueryParam("token") String queryToken,
                                               @HeaderParam("X-Participant-Token") String headerToken) {
        requireAccess(sessionId, headerToken != null ? headerToken : queryToken);
        return TranscriptSegment.findBySessionOrdered(sessionId).stream().map(TranscriptSegmentDto::from).toList();
    }

    @GET
    @Path("/{sessionId}/translations")
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public List<TranslationSegmentDto> translations(@PathParam("sessionId") UUID sessionId,
                                                    @QueryParam("language") String language,
                                                    @QueryParam("token") String queryToken,
                                                    @HeaderParam("X-Participant-Token") String headerToken) {
        requireAccess(sessionId, headerToken != null ? headerToken : queryToken);
        List<UUID> ids = TranscriptSegment.findBySessionOrdered(sessionId).stream().map(s -> s.id).toList();
        return TranslationSegment.findBySegments(ids).stream()
                .filter(t -> language == null || t.targetLanguage.equalsIgnoreCase(language))
                .map(TranslationSegmentDto::from)
                .toList();
    }

    private LiveSession requireAccess(UUID sessionId, String participantToken) {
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
