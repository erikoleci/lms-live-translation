package com.tili.livetranslation.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;
import java.util.UUID;

/**
 * Minimal object storage (spec 5.1 "Object Storage: optional for recorded audio and generated
 * TTS chunks"). Backed by a local directory; paths stored in the DB are relative keys, so the
 * implementation can be swapped for S3/MinIO without touching the data model.
 */
@ApplicationScoped
public class ObjectStorageService {

    private static final Logger LOG = Logger.getLogger(ObjectStorageService.class);

    @ConfigProperty(name = "zana.storage.dir", defaultValue = "./data")
    String baseDir;

    public String put(String category, String extension, byte[] bytes) {
        String key = category + "/" + UUID.randomUUID() + "." + extension;
        try {
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
            return key;
        } catch (IOException e) {
            throw new IllegalStateException("Could not store object " + key, e);
        }
    }

    /** Opens a stream for incremental writes (live recording). */
    public OutputStream openForWrite(String key) throws IOException {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        return Files.newOutputStream(target, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    public InputStream openForRead(String key) throws IOException {
        return Files.newInputStream(resolve(key));
    }

    public byte[] get(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read object " + key, e);
        }
    }

    public boolean exists(String key) {
        return key != null && Files.exists(resolve(key));
    }

    public long size(String key) {
        try {
            return Files.size(resolve(key));
        } catch (IOException e) {
            return 0;
        }
    }

    public void delete(String key) {
        if (key == null) return;
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            LOG.warnf("Could not delete object %s: %s", key, e.getMessage());
        }
    }

    public Path resolve(String key) {
        Path base = Paths.get(baseDir).toAbsolutePath().normalize();
        Path p = base.resolve(key).normalize();
        if (!p.startsWith(base)) throw new IllegalArgumentException("Invalid storage key");
        return p;
    }
}
