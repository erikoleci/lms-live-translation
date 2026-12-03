package com.tili.livetranslation.provider.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Shared JDK HTTP client helpers for provider adapters (no vendor SDKs needed). */
public final class Http {

    public static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public static final ObjectMapper JSON = new ObjectMapper();

    public static final String BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    private Http() {}

    public static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }

    public static CompletableFuture<String> sendForString(HttpRequest request) {
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(r -> {
                    if (r.statusCode() / 100 != 2) {
                        throw new ProviderHttpException(r.statusCode(), abbreviate(r.body()));
                    }
                    return r.body();
                });
    }

    public static CompletableFuture<JsonNode> sendForJson(HttpRequest request) {
        return sendForString(request).thenApply(body -> {
            try {
                return JSON.readTree(body);
            } catch (Exception e) {
                throw new IllegalStateException("Invalid JSON from provider", e);
            }
        });
    }

    public static CompletableFuture<byte[]> sendForBytes(HttpRequest request) {
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
                .thenApply(r -> {
                    if (r.statusCode() / 100 != 2) {
                        throw new ProviderHttpException(r.statusCode(),
                                abbreviate(new String(r.body(), StandardCharsets.UTF_8)));
                    }
                    if (r.body() == null || r.body().length == 0) {
                        throw new IllegalStateException("Empty audio from provider");
                    }
                    return r.body();
                });
    }

    public static HttpRequest.BodyPublisher jsonBody(Object value) {
        try {
            return HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(value), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** Builds a multipart/form-data body; returns [boundary, publisher]. */
    public static Multipart multipart() {
        return new Multipart();
    }

    public static final class Multipart {
        private final String boundary = "----zana" + UUID.randomUUID().toString().replace("-", "");
        private final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();

        public Multipart field(String name, String value) {
            write("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
            return this;
        }

        public Multipart file(String name, String filename, String contentType, byte[] bytes) {
            write("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"; filename=\""
                    + filename + "\"\r\nContent-Type: " + contentType + "\r\n\r\n");
            out.writeBytes(bytes);
            write("\r\n");
            return this;
        }

        public String contentType() {
            return "multipart/form-data; boundary=" + boundary;
        }

        public HttpRequest.BodyPublisher publisher() {
            write("--" + boundary + "--\r\n");
            return HttpRequest.BodyPublishers.ofByteArray(out.toByteArray());
        }

        private void write(String s) {
            out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    public static URI uri(String base, String path) {
        String b = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        return URI.create(b + path);
    }

    private static String abbreviate(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }

    public static class ProviderHttpException extends RuntimeException {
        public final int status;

        public ProviderHttpException(int status, String body) {
            super("HTTP " + status + ": " + body);
            this.status = status;
        }
    }
}
