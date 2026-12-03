package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;
import com.tili.livetranslation.dto.TranslationSegmentDto;
import com.tili.livetranslation.security.TranscriptAccess;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

import java.util.List;
import java.util.UUID;

/** Spec 6.1: GET /api/sessions/{id}/translations[?language=en] — same access rules as the transcript. */
@Path("/api/sessions/{sessionId}/translations")
public class TranslationResource {

    @Inject
    TranscriptAccess access;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public List<TranslationSegmentDto> translations(@PathParam("sessionId") UUID sessionId,
                                                    @QueryParam("language") String language,
                                                    @QueryParam("token") String queryToken,
                                                    @HeaderParam("X-Participant-Token") String headerToken) {
        access.require(sessionId, headerToken != null ? headerToken : queryToken);
        List<UUID> ids = TranscriptSegment.findBySessionOrdered(sessionId).stream().map(s -> s.id).toList();
        return TranslationSegment.findBySegments(ids).stream()
                .filter(t -> language == null || t.targetLanguage.equalsIgnoreCase(language))
                .map(TranslationSegmentDto::from)
                .toList();
    }

}
