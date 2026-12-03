package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.AudioRecording;
import com.tili.livetranslation.provider.support.Wav;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional server-side recording of the teacher's audio (spec 4.2). Raw PCM is appended per
 * session (so reconnects continue the same recording) and wrapped into a WAV file linked to the
 * session whenever the teacher's audio stream closes. Off by default (spec 5.1/11).
 */
@ApplicationScoped
public class RecordingService {

    private static final Logger LOG = Logger.getLogger(RecordingService.class);

    @Inject
    ObjectStorageService storage;

    @Inject
    AdminSettingsService settings;

    private final Map<UUID, OutputStream> open = new ConcurrentHashMap<>();

    public void append(UUID sessionId, byte[] pcm) {
        try {
            OutputStream out = open.computeIfAbsent(sessionId, id -> {
                try {
                    var path = storage.resolve(pcmKey(id));
                    Files.createDirectories(path.getParent());
                    return Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            synchronized (out) {
                out.write(pcm);
            }
        } catch (Exception e) {
            LOG.warnf("Recording write failed for %s: %s", sessionId, e.getMessage());
        }
    }

    /** Closes the raw stream and (re)builds the WAV + audio_recording row. */
    public void finish(UUID sessionId, int sampleRate) {
        OutputStream out = open.remove(sessionId);
        if (out == null) return;
        try {
            synchronized (out) {
                out.close();
            }
            String pcmKey = pcmKey(sessionId);
            long pcmSize = storage.size(pcmKey);
            if (pcmSize == 0) return;
            String wavKey = "recordings/" + sessionId + ".wav";
            try (OutputStream wav = storage.openForWrite(wavKey); InputStream in = storage.openForRead(pcmKey)) {
                wav.write(Wav.header((int) Math.min(pcmSize, Integer.MAX_VALUE), sampleRate));
                in.transferTo(wav);
            }
            long duration = Wav.durationMs(pcmSize, sampleRate);
            long size = storage.size(wavKey);
            QuarkusTransaction.requiringNew().run(() -> {
                AudioRecording rec = AudioRecording.findBySession(sessionId);
                boolean isNew = rec == null;
                if (isNew) {
                    rec = new AudioRecording();
                    rec.sessionId = sessionId;
                    rec.retentionUntil = Instant.now().plus(settings.recordingRetentionDays(), ChronoUnit.DAYS);
                }
                rec.filePath = wavKey;
                rec.format = "wav";
                rec.sampleRateHz = sampleRate;
                rec.durationMs = duration;
                rec.sizeBytes = size;
                if (isNew) rec.persist();
            });
        } catch (Exception e) {
            LOG.warnf("Could not finalize recording for %s: %s", sessionId, e.getMessage());
        }
    }

    /** Deletes the recording files (raw + wav). */
    public void deleteFiles(UUID sessionId, String wavKey) {
        storage.delete(wavKey);
        storage.delete(pcmKey(sessionId));
    }

    private static String pcmKey(UUID sessionId) {
        return "recordings/" + sessionId + ".pcm";
    }
}
