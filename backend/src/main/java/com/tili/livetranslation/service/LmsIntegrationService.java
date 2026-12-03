package com.tili.livetranslation.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * LMS integration layer (spec 10). MVP: no integration necessary, so every authenticated
 * user is treated as enrolled. When {@code lmsIntegrationEnabled} is switched on in the admin
 * settings, plug the TILI course-membership lookup in here (course ID is already stored on
 * every session as live_session.course_id).
 */
@ApplicationScoped
public class LmsIntegrationService {

    @Inject
    AdminSettingsService settings;

    public boolean isEnrolled(String userId, String courseId) {
        if (!Boolean.TRUE.equals(settings.get().lmsIntegrationEnabled()) || courseId == null) {
            return true;
        }
        // TILI course-membership API is not available yet; keep access open rather than locking students out.
        return true;
    }

    public boolean canTeach(String userId, String courseId) {
        return true;
    }
}
