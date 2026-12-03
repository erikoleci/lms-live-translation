package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveParticipant;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.dto.JoinRequest;
import com.tili.livetranslation.dto.ParticipantResponse;
import com.tili.livetranslation.dto.ParticipantUpdateRequest;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.ParticipantService;
import com.tili.livetranslation.service.SessionService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/**
 * Spec 6.1 "Join / Access". Students are usually anonymous: they prove who they are with the
 * join token (header {@code X-Participant-Token}) returned when they joined.
 */
@Path("/api/sessions/{sessionId}/participants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ParticipantResource {

    @Inject
    ParticipantService participantService;

    @Inject
    SessionService sessionService;

    @Inject
    CurrentUser user;

    @Inject
    WsTokenService tokens;

    @POST
    @Transactional
    public Response join(@PathParam("sessionId") UUID sessionId, @Valid JoinRequest req) {
        LiveParticipant participant = participantService.join(sessionId, user.id(), req);
        String token = tokens.issue(sessionId, participant.id.toString(), Channel.STUDENT);
        return Response.status(Response.Status.CREATED)
                .entity(ParticipantResponse.from(participant, token))
                .build();
    }

    @GET
    @Transactional
    public List<ParticipantResponse> list(@PathParam("sessionId") UUID sessionId) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        return participantService.list(sessionId).stream().map(ParticipantResponse::from).toList();
    }

    @GET
    @Path("/{participantId}")
    @Transactional
    public ParticipantResponse get(@PathParam("sessionId") UUID sessionId,
                                   @PathParam("participantId") UUID participantId,
                                   @HeaderParam("X-Participant-Token") String token) {
        requireSelfOrTeacher(sessionId, participantId, token);
        return ParticipantResponse.from(participantService.getOrThrow(sessionId, participantId));
    }

    @PATCH
    @Path("/{participantId}")
    @Transactional
    public ParticipantResponse update(@PathParam("sessionId") UUID sessionId,
                                      @PathParam("participantId") UUID participantId,
                                      @HeaderParam("X-Participant-Token") String token,
                                      ParticipantUpdateRequest req) {
        requireSelfOrTeacher(sessionId, participantId, token);
        return ParticipantResponse.from(participantService.updatePreferences(sessionId, participantId, req));
    }

    @DELETE
    @Path("/{participantId}")
    @Transactional
    public Response leave(@PathParam("sessionId") UUID sessionId,
                          @PathParam("participantId") UUID participantId,
                          @HeaderParam("X-Participant-Token") String token) {
        requireSelfOrTeacher(sessionId, participantId, token);
        participantService.leave(sessionId, participantId);
        return Response.noContent().build();
    }

    private void requireSelfOrTeacher(UUID sessionId, UUID participantId, String token) {
        boolean self = tokens.verifyFor(token, sessionId, Channel.STUDENT)
                .map(c -> c.subject().equals(participantId.toString())).orElse(false);
        if (self) return;
        LiveSession session = sessionService.getOrThrow(sessionId);
        if (!user.ownsOrAdmin(session)) {
            throw new ForbiddenException("Not allowed to access this participant.");
        }
    }
}
