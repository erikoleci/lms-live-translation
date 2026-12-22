package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.SessionState;
import com.tili.livetranslation.dto.*;
import com.tili.livetranslation.exception.ForbiddenException;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.security.WsTokenService;
import com.tili.livetranslation.security.WsTokenService.Channel;
import com.tili.livetranslation.service.AdminSettingsService;
import com.tili.livetranslation.service.LmsIntegrationService;
import com.tili.livetranslation.service.SessionService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import com.tili.livetranslation.exception.BadRequestException;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.*;

/** Spec 6.1 "Sessions", "Session State", "Join / Access" (public part). */
@Path("/api/sessions")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SessionResource {

    @Inject
    SessionService sessionService;

    @Inject
    CurrentUser user;

    @Inject
    WsTokenService tokens;

    @Inject
    AdminSettingsService settings;

    @Inject
    LmsIntegrationService lms;

    @POST
    @Transactional
    public Response create(@Valid CreateSessionRequest req) {
        String teacherId = user.requireTeacher();
        if (!lms.canTeach(teacherId, req.courseId())) {
            throw new ForbiddenException("Only teachers of this course can start sessions.");
        }
        LiveSession session = sessionService.createSession(teacherId, req);
        return Response.status(Response.Status.CREATED)
                .entity(SessionResponse.from(session, 0))
                .build();
    }

    /** Teachers see their own sessions, admins those of their teachers, the superadmin all. ?teacherId= narrows it. */
    @GET
    @Transactional
    public List<SessionResponse> list(@QueryParam("courseId") String courseId,
                                      @QueryParam("status") String status,
                                      @QueryParam("teacherId") String teacherId) {
        user.requireTeacher();
        StringBuilder query = new StringBuilder("1 = 1");
        List<Object> params = new ArrayList<>();
        user.visibleTeacherIds().ifPresent(ids -> {
            params.add(ids);
            query.append(" and teacherId in ?").append(params.size());
        });
        if (teacherId != null && !teacherId.isBlank()) {
            params.add(teacherId);
            query.append(" and teacherId = ?").append(params.size());
        }
        if (courseId != null && !courseId.isBlank()) {
            params.add(courseId);
            query.append(" and courseId = ?").append(params.size());
        }
        if (status != null && !status.isBlank()) {
            params.add(parseState(status));
            query.append(" and status = ?").append(params.size());
        }
        query.append(" order by createdAt desc");
        return LiveSession.<LiveSession>list(query.toString(), params.toArray()).stream()
                .map(s -> SessionResponse.from(s, sessionService.activeParticipantCount(s.id)))
                .toList();
    }

    @GET
    @Path("/{sessionId}")
    @Transactional
    public SessionResponse get(@PathParam("sessionId") UUID sessionId) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        user.requireOwnerOrAdmin(session);
        return SessionResponse.from(session, sessionService.activeParticipantCount(sessionId));
    }

    @PATCH
    @Path("/{sessionId}")
    @Transactional
    public SessionResponse update(@PathParam("sessionId") UUID sessionId, SessionUpdateRequest req) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        LiveSession session = sessionService.updateSession(sessionId, req);
        return SessionResponse.from(session, sessionService.activeParticipantCount(sessionId));
    }

    @DELETE
    @Path("/{sessionId}")
    @Transactional
    public Response delete(@PathParam("sessionId") UUID sessionId) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        sessionService.deleteSession(sessionId);
        return Response.noContent().build();
    }

    /**
     * PATCH /api/sessions/{id}/state {"state":"ACTIVE"} — replaces start/pause/resume/end endpoints.
     * Also accepts ?state= for older clients.
     */
    @PATCH
    @Path("/{sessionId}/state")
    @Transactional
    public SessionResponse changeState(@PathParam("sessionId") UUID sessionId,
                                       @QueryParam("state") String stateParam,
                                       SessionStateUpdateRequest req) {
        user.requireOwnerOrAdmin(sessionService.getOrThrow(sessionId));
        String state = req != null && req.state() != null ? req.state() : stateParam;
        if (state == null) throw new BadRequestException("state is required");
        LiveSession session = sessionService.changeState(sessionId, parseState(state));
        return SessionResponse.from(session, sessionService.activeParticipantCount(sessionId));
    }

    /** Short-lived token for the teacher/admin WebSocket channels (browsers can't send auth headers on WS). */
    @GET
    @Path("/{sessionId}/ws-token")
    @Transactional
    public Map<String, Object> wsToken(@PathParam("sessionId") UUID sessionId) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        user.requireOwnerOrAdmin(session);
        Map<String, Object> out = new HashMap<>();
        out.put("teacherToken", tokens.issue(sessionId, user.id(), Channel.TEACHER));
        if (user.isAdmin()) out.put("adminToken", tokens.issue(sessionId, user.id(), Channel.ADMIN));
        return out;
    }

    @GET
    @Path("/{sessionId}/join-info")
    @Transactional
    public JoinInfoResponse joinInfo(@PathParam("sessionId") UUID sessionId) {
        return toJoinInfo(sessionService.getOrThrow(sessionId));
    }

    /** Public lookup for the student "enter join code" screen and QR links. */
    @GET
    @Path("/by-code/{joinCode}")
    @Transactional
    public JoinInfoResponse joinInfoByCode(@PathParam("joinCode") String joinCode) {
        return toJoinInfo(sessionService.getByJoinCodeOrThrow(joinCode));
    }

    private JoinInfoResponse toJoinInfo(LiveSession session) {
        long count = sessionService.activeParticipantCount(session.id);
        Map<String, List<String>> voices = new LinkedHashMap<>();
        for (String lang : session.selectableLanguages()) voices.put(lang, settings.voicesFor(lang));
        return new JoinInfoResponse(
                session.id, session.title, session.courseId, session.joinCode, session.sourceLanguage,
                session.targetLanguageList(), session.status.name(), session.accessMode.name(),
                session.accessMode.name().equals("CLOSED"), count, session.maxParticipants,
                session.recordingEnabled, session.studentTranscriptDownloadEnabled, voices);
    }

    private static SessionState parseState(String s) {
        try {
            return SessionState.valueOf(s.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Unknown state: " + s);
        }
    }
}
