package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;
import com.tili.livetranslation.domain.TtsChunk;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.exception.NotFoundException;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.ObjectStorageService;
import com.tili.livetranslation.service.SessionService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;

import java.util.UUID;

/**
 * Serves generated translated-audio chunks announced by TTS_AUDIO_CHUNK_READY.
 * Students pass their join token as {@code ?token=} (an &lt;audio&gt; element can't send headers).
 */
@Path("/api/sessions/{sessionId}/tts-chunks/{chunkId}")
public class TtsChunkResource {

    @Inject
    ObjectStorageService storage;

    @Inject
    WsTokenService tokens;

    @Inject
    CurrentUser user;

    @Inject
    SessionService sessionService;

    @GET
    @Transactional
    public Response get(@PathParam("sessionId") UUID sessionId, @PathParam("chunkId") UUID chunkId,
                        @QueryParam("token") String token) {
        boolean allowed = tokens.verifyFor(token, sessionId, Channel.STUDENT, Channel.TEACHER, Channel.ADMIN).isPresent()
                || user.ownsOrAdmin(sessionService.getOrThrow(sessionId));
        if (!allowed) throw new ForbiddenException("Join token required.");

        TtsChunk chunk = TtsChunk.findById(chunkId);
        if (chunk == null || chunk.filePath == null) throw new NotFoundException("Audio chunk not found.");
        TranslationSegment t = TranslationSegment.findById(chunk.translationSegmentId);
        TranscriptSegment s = t == null ? null : TranscriptSegment.findById(t.transcriptSegmentId);
        if (s == null || !s.sessionId.equals(sessionId)) throw new NotFoundException("Audio chunk not found.");

        byte[] bytes = storage.get(chunk.filePath);
        return Response.ok(bytes, chunk.mimeType == null ? "audio/mpeg" : chunk.mimeType)
                .header("Cache-Control", "private, max-age=3600")
                .build();
    }
}
