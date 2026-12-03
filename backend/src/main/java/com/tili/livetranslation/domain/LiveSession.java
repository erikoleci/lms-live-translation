package com.tili.livetranslation.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "live_session")
public class LiveSession extends PanacheEntityBase {

    @Id
    @GeneratedValue
    public UUID id;

    @Column(nullable = false)
    public String title;

    @Column(name = "teacher_id", nullable = false)
    public String teacherId;

    @Column(name = "course_id")
    public String courseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_mode", nullable = false)
    public AccessMode accessMode = AccessMode.OPEN;

    @Column(name = "source_language", nullable = false)
    public String sourceLanguage; // IT / EN / SQ

    @Column(name = "auto_detect_source", nullable = false)
    public boolean autoDetectSource = false;

    /** Comma-separated language codes, e.g. "IT,EN,SQ" */
    @Column(name = "target_languages", nullable = false)
    public String targetLanguages;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public SessionState status = SessionState.CREATED;

    @Column(name = "join_code", nullable = false, unique = true)
    public String joinCode;

    @Column(name = "recording_enabled", nullable = false)
    public boolean recordingEnabled = false;

    @Column(name = "student_transcript_download_enabled", nullable = false)
    public boolean studentTranscriptDownloadEnabled = false;

    @Column(name = "max_participants", nullable = false)
    public int maxParticipants = 300;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt = Instant.now();

    @Column(name = "started_at")
    public Instant startedAt;

    @Column(name = "ended_at")
    public Instant endedAt;

    @Column(name = "expires_at")
    public Instant expiresAt;

    @Column(name = "last_activity_at")
    public Instant lastActivityAt;

    /** Spec 11: "Store transcripts only if enabled by teacher/admin". */
    @Column(name = "transcript_storage_enabled", nullable = false)
    public boolean transcriptStorageEnabled = true;

    /** Running estimate of paid-provider spend for this session (spec 12 "cost budget per session"). */
    @Column(name = "cost_spent_cents", nullable = false)
    public long costSpentCents = 0;

    @Version
    public long version;

    public List<String> targetLanguageList() {
        if (targetLanguages == null || targetLanguages.isBlank()) return List.of();
        return java.util.Arrays.stream(targetLanguages.split(","))
                .map(String::trim).filter(l -> !l.isEmpty()).toList();
    }

    /** Source + targets: every language a participant may select. */
    public java.util.Set<String> selectableLanguages() {
        java.util.Set<String> langs = new java.util.LinkedHashSet<>();
        if (sourceLanguage != null) langs.add(sourceLanguage);
        langs.addAll(targetLanguageList());
        return langs;
    }

    public boolean isTerminal() {
        return status == SessionState.ENDED || status == SessionState.EXPIRED || status == SessionState.FAILED;
    }

    public static LiveSession findByJoinCode(String joinCode) {
        return find("joinCode", joinCode).firstResult();
    }

    /** CREATED/WAITING sessions never started before the cutoff. */
    public static List<LiveSession> findNotStartedBefore(Instant cutoff) {
        return list("status in ?1 and createdAt < ?2",
                List.of(SessionState.WAITING, SessionState.CREATED), cutoff);
    }

    /** ACTIVE/PAUSED sessions with no transcript/audio activity since the cutoff. */
    public static List<LiveSession> findRunningInactiveSince(Instant cutoff) {
        return list("status in ?1 and coalesce(lastActivityAt, startedAt, createdAt) < ?2",
                List.of(SessionState.ACTIVE, SessionState.PAUSED), cutoff);
    }

    /** ACTIVE/PAUSED sessions started before the cutoff (max-duration enforcement). */
    public static List<LiveSession> findRunningStartedBefore(Instant cutoff) {
        return list("status in ?1 and startedAt < ?2",
                List.of(SessionState.ACTIVE, SessionState.PAUSED), cutoff);
    }
}
