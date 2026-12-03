package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.AudioRecording;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.dto.RecordingUpdateRequest;
import com.tili.livetranslation.exception.NotFoundException;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.service.ObjectStorageService;
import com.tili.livetranslation.service.RecordingService;
import com.tili.livetranslation.service.SessionService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Spec 4.2 / 6.1 "Recording": optional, off by default, linked to the session, retained or
 * deleted by policy, and never available to students.
 */
@Path("/api/sessions/{sessionId}/recording")
public class RecordingResource {

    @Inject
    SessionService sessionService;

    @Inject
    CurrentUser user;

    @Inject
    ObjectStorageService storage;

    @Inject
    RecordingService recordingService;

    /** Download/play the WAV recording; {@code ?meta=true} returns metadata as JSON instead. */
    @GET
    @Transactional
    public Response download(@PathParam("sessionId") UUID sessionId, @QueryParam("meta") boolean meta) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        user.requireOwnerOrAdmin(session);
        AudioRecording recording = AudioRecording.findBySession(sessionId);
        if (recording == null || recording.filePath == null || !storage.exists(recording.filePath)) {
            throw new NotFoundException("No recording available for this session.");
        }
        if (meta) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", recording.id);
            m.put("format", recording.format);
            m.put("durationMs", recording.durationMs);
            m.put("sizeBytes", recording.sizeBytes);
            m.put("retentionUntil", recording.retentionUntil);
            m.put("createdAt", recording.createdAt);
            return Response.ok(m, MediaType.APPLICATION_JSON).build();
        }
        String key = recording.filePath;
        StreamingOutput body = out -> {
            try (var in = storage.openForRead(key)) {
                in.transferTo(out);
            }
        };
        return Response.ok(body, "audio/wav")
                .header("Content-Disposition", "attachment; filename=\"recording-" + session.joinCode + ".wav\"")
                .header("Content-Length", storage.size(key))
                .build();
    }

    @PATCH
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public Response updateRetention(@PathParam("sessionId") UUID sessionId, RecordingUpdateRequest req) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        AudioRecording recording = AudioRecording.findBySession(sessionId);
        if (recording == null) {
            throw new NotFoundException("No recording available for this session.");
        }
        recording.retentionUntil = req.retentionUntil();
        return Response.ok(Map.of("retentionUntil", String.valueOf(recording.retentionUntil))).build();
    }

    @DELETE
    @Transactional
    public Response delete(@PathParam("sessionId") UUID sessionId) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        AudioRecording recording = AudioRecording.findBySession(sessionId);
        if (recording != null) {
            recordingService.deleteFiles(sessionId, recording.filePath);
            recording.deletedAt = Instant.now();
            recording.filePath = null;
        }
        return Response.noContent().build();
    }
}
