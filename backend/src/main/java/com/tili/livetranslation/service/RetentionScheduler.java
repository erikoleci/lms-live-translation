package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.AudioRecording;
import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TtsChunk;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Spec 11 "Apply retention policy, e.g. 30/90/180 days" and "store transcripts only if enabled":
 * <ul>
 *   <li>transcripts (+ translations) of sessions ended longer ago than transcriptRetentionDays are deleted,</li>
 *   <li>transcripts of sessions with transcript storage disabled are deleted shortly after the session ends,</li>
 *   <li>recordings past retention_until are deleted (file + soft-delete row),</li>
 *   <li>generated TTS audio files are purged one day after the session ends.</li>
 * </ul>
 */
@ApplicationScoped
public class RetentionScheduler {

    private static final Logger LOG = Logger.getLogger(RetentionScheduler.class);

    @Inject
    AdminSettingsService settings;

    @Inject
    ObjectStorageService storage;

    @Inject
    RecordingService recordingService;

    @Scheduled(every = "10m", delayed = "1m", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void purge() {
        try {
            purgeTranscripts();
            purgeRecordings();
            purgeTtsAudio();
        } catch (Exception e) {
            LOG.warnf("Retention purge failed: %s", e.getMessage());
        }
    }

    void purgeTranscripts() {
        Instant now = Instant.now();
        Instant retentionCutoff = now.minus(settings.transcriptRetentionDays(), ChronoUnit.DAYS);
        Instant noStorageCutoff = now.minus(10, ChronoUnit.MINUTES);
        QuarkusTransaction.requiringNew().run(() -> {
            List<UUID> expired = LiveSession.<LiveSession>list(
                            "endedAt is not null and (endedAt < ?1 or (transcriptStorageEnabled = false and endedAt < ?2))",
                            retentionCutoff, noStorageCutoff)
                    .stream().map(s -> s.id).toList();
            for (UUID id : expired) {
                deleteTtsFiles(id);
                long n = TranscriptSegment.delete("sessionId", id); // translations + tts rows cascade in the DB
                if (n > 0) LOG.infof("Retention: deleted %d transcript segments of session %s", n, id);
            }
        });
    }

    void purgeRecordings() {
        QuarkusTransaction.requiringNew().run(() -> {
            List<AudioRecording> due = AudioRecording.list("deletedAt is null and retentionUntil < ?1", Instant.now());
            for (AudioRecording r : due) {
                recordingService.deleteFiles(r.sessionId, r.filePath);
                r.deletedAt = Instant.now();
                r.filePath = null;
                LOG.infof("Retention: deleted recording of session %s", r.sessionId);
            }
        });
    }

    void purgeTtsAudio() {
        Instant cutoff = Instant.now().minus(1, ChronoUnit.DAYS);
        QuarkusTransaction.requiringNew().run(() -> {
            List<UUID> ended = LiveSession.<LiveSession>list("endedAt < ?1 and endedAt > ?2",
                            cutoff, cutoff.minus(3, ChronoUnit.DAYS))
                    .stream().map(s -> s.id).toList();
            for (UUID id : ended) deleteTtsFiles(id);
        });
    }

    private void deleteTtsFiles(UUID sessionId) {
        List<TtsChunk> chunks = TtsChunk.list(
                "filePath is not null and translationSegmentId in (select t.id from TranslationSegment t, "
                        + "TranscriptSegment s where t.transcriptSegmentId = s.id and s.sessionId = ?1)", sessionId);
        for (TtsChunk c : chunks) {
            storage.delete(c.filePath);
            c.filePath = null;
        }
    }
}
