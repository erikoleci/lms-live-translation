package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.dto.TranscriptSegmentDto;
import com.tili.livetranslation.security.TranscriptAccess;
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
@Path("/api/sessions/{sessionId}/transcript")
public class TranscriptResource {

    @Inject
    TranscriptAccess access;

    @Inject
    TranscriptExportService exportService;

    /**
     * Full transcript with translations as JSON, or a downloadable file with
     * {@code ?format=txt|srt|vtt} (optionally {@code &language=EN} for one translation).
     */
    @GET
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
    @Path("/segments")
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public List<TranscriptSegmentDto> segments(@PathParam("sessionId") UUID sessionId,
                                               @QueryParam("token") String queryToken,
                                               @HeaderParam("X-Participant-Token") String headerToken) {
        requireAccess(sessionId, headerToken != null ? headerToken : queryToken);
        return TranscriptSegment.findBySessionOrdered(sessionId).stream().map(TranscriptSegmentDto::from).toList();
    }

    private LiveSession requireAccess(UUID sessionId, String token) {
        return access.require(sessionId, token);
    }
}
