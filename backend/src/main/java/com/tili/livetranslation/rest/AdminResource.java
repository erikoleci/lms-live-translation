package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.SessionState;
import com.tili.livetranslation.dto.AdminSettingsDto;
import com.tili.livetranslation.dto.SessionResponse;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.service.AdminSettingsService;
import com.tili.livetranslation.service.SessionService;
import com.tili.livetranslation.service.UsageStatsService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Spec 2 (Admin role) + 12. Settings belong to the superadmin; statistics and live sessions are
 * available to every admin, limited to the teachers it manages.
 */
@Path("/api/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminResource {

    @Inject
    CurrentUser user;

    @Inject
    AdminSettingsService settings;

    @Inject
    UsageStatsService usageStats;

    @Inject
    SessionService sessionService;

    @GET
    @Path("/settings")
    public AdminSettingsDto getSettings() {
        user.requireSuperAdmin();
        return settings.get();
    }

    @PATCH
    @Path("/settings")
    public AdminSettingsDto updateSettings(AdminSettingsDto patch) {
        user.requireSuperAdmin();
        return settings.update(patch);
    }

    /** Usage statistics for the last {@code days} days (default 30). */
    @GET
    @Path("/usage")
    @Transactional
    public Map<String, Object> usage(@QueryParam("days") @DefaultValue("30") int days) {
        user.requireAdmin();
        Instant since = Instant.now().minus(Math.max(1, Math.min(days, 366)), ChronoUnit.DAYS);
        return usageStats.summary(since, user.visibleTeacherIds());
    }

    /** Sessions currently running (for the admin live monitor). */
    @GET
    @Path("/live-sessions")
    @Transactional
    public List<SessionResponse> liveSessions() {
        user.requireAdmin();
        Optional<List<String>> visible = user.visibleTeacherIds();
        return LiveSession.<LiveSession>list("status in ?1 order by startedAt desc",
                        List.of(SessionState.ACTIVE, SessionState.PAUSED, SessionState.WAITING, SessionState.CREATED))
                .stream()
                .filter(s -> visible.isEmpty() || visible.get().contains(s.teacherId))
                .map(s -> SessionResponse.from(s, sessionService.activeParticipantCount(s.id)))
                .toList();
    }
}
