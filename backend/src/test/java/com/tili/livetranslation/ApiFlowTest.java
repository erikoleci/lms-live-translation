package com.tili.livetranslation;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import io.vertx.core.Vertx;
import io.vertx.core.http.WebSocket;
import io.vertx.core.http.WebSocketConnectOptions;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end flow against a real PostgreSQL: teacher creates a session, student joins by code,
 * teacher speech (browser-STT text channel) becomes a stored, broadcast transcript, session ends,
 * transcript is exported. Covers the acceptance criteria of spec section 15 that don't need audio.
 */
@QuarkusTest
class ApiFlowTest {

    @TestHTTPResource("/")
    URI baseUri;

    @Inject
    Vertx vertx;

    private RequestSpecification as(String user, String roles) {
        return given().header("X-Zana-User", user).header("X-Zana-Roles", roles).contentType(ContentType.JSON);
    }

    private RequestSpecification teacher() {
        return as("teacher-1", "teacher");
    }

    @Test
    void publicConfig() {
        given().get("/api/config").then().statusCode(200)
                .body("enabledSourceLanguages", hasItems("IT", "EN", "SQ"))
                .body("serverTranslation", is(true));
    }

    @Test
    void anonymousCannotCreateAndStrangersCannotControl() {
        given().contentType(ContentType.JSON)
                .body(Map.of("title", "X", "sourceLanguage", "IT", "targetLanguages", List.of("EN")))
                .post("/api/sessions").then().statusCode(401);

        String id = teacher().body(Map.of("title", "Owned", "sourceLanguage", "IT", "targetLanguages", List.of("EN")))
                .post("/api/sessions").then().statusCode(201).extract().path("id");
        as("teacher-2", "teacher").get("/api/sessions/" + id).then().statusCode(403);
        as("teacher-2", "teacher").body(Map.of("state", "ACTIVE")).patch("/api/sessions/" + id + "/state")
                .then().statusCode(403);
        as("boss", "superadmin").get("/api/sessions/" + id).then().statusCode(200);
    }

    @Test
    void createsSessionWithNoTargetLanguages() {
        // Teacher leaves targets empty; students pick any language later. Must not be a 400.
        teacher().body(Map.of("title", "Open targets", "sourceLanguage", "SQ"))
                .post("/api/sessions").then().statusCode(201).body("status", is("CREATED"));
    }

    @Test
    void createsSessionWithAutoDetect() {
        teacher().body(Map.of("title", "Auto", "sourceLanguage", "AUTO", "autoDetectSource", true))
                .post("/api/sessions").then().statusCode(201);
    }

    @Test
    void rejectsDisabledLanguagesAndBadTransitions() {
        teacher().body(Map.of("title", "Bad", "sourceLanguage", "ZZ", "targetLanguages", List.of("EN")))
                .post("/api/sessions").then().statusCode(400);
        String id = teacher().body(Map.of("title", "T", "sourceLanguage", "EN", "targetLanguages", List.of("IT")))
                .post("/api/sessions").then().statusCode(201).extract().path("id");
        teacher().body(Map.of("state", "PAUSED")).patch("/api/sessions/" + id + "/state").then().statusCode(409);
        teacher().body(Map.of("state", "ENDED")).patch("/api/sessions/" + id + "/state").then().statusCode(409);
        teacher().body(Map.of("state", "ACTIVE")).patch("/api/sessions/" + id + "/state").then().statusCode(200);
        teacher().body(Map.of("state", "CREATED")).patch("/api/sessions/" + id + "/state").then().statusCode(409);
    }

    @Test
    void fullLiveFlow() throws Exception {
        // teacher creates the session
        var created = teacher().body(Map.of(
                        "title", "Machine Learning 101", "courseId", "cs401", "sourceLanguage", "IT",
                        "targetLanguages", List.of("EN", "SQ"), "accessMode", "OPEN",
                        "studentTranscriptDownloadEnabled", true, "maxParticipants", 50))
                .post("/api/sessions").then().statusCode(201)
                .body("status", is("CREATED")).body("joinCode", notNullValue())
                .extract();
        String id = created.path("id");
        String code = created.path("joinCode");

        teacher().body(Map.of("state", "WAITING")).patch("/api/sessions/" + id + "/state")
                .then().statusCode(200).body("status", is("WAITING"));

        // QR code
        given().get("/api/sessions/" + id + "/qr-code").then().statusCode(200).contentType("image/png");
        given().get("/api/sessions/" + id + "/qr-code/payload").then().statusCode(200)
                .body("joinUrl", endsWith("/#/student/join/" + code));

        // student looks up the code and joins (consent required)
        given().get("/api/sessions/by-code/" + code.toLowerCase()).then().statusCode(200)
                .body("sessionId", is(id)).body("targetLanguages", hasItems("EN", "SQ"));
        given().contentType(ContentType.JSON)
                .body(Map.of("targetLanguage", "EN", "anonymousName", "Ana", "consentAccepted", false))
                .post("/api/sessions/" + id + "/participants").then().statusCode(400);
        var joined = given().contentType(ContentType.JSON)
                .body(Map.of("targetLanguage", "EN", "anonymousName", "Ana", "consentAccepted", true))
                .post("/api/sessions/" + id + "/participants").then().statusCode(201)
                .body("joinToken", notNullValue()).extract();
        String participantId = joined.path("id");
        String studentToken = joined.path("joinToken");

        // student changes language mid-session using its token; a stranger can't
        given().contentType(ContentType.JSON).header("X-Participant-Token", studentToken)
                .body(Map.of("targetLanguage", "SQ", "audioEnabled", true))
                .patch("/api/sessions/" + id + "/participants/" + participantId).then().statusCode(200)
                .body("targetLanguage", is("SQ")).body("voiceCode", startsWith("sq-"));
        given().contentType(ContentType.JSON).body(Map.of("targetLanguage", "IT"))
                .patch("/api/sessions/" + id + "/participants/" + participantId).then().statusCode(403);
        given().contentType(ContentType.JSON).header("X-Participant-Token", studentToken)
                .body(Map.of("targetLanguage", "ZZ"))
                .patch("/api/sessions/" + id + "/participants/" + participantId).then().statusCode(400);

        teacher().get("/api/sessions/" + id + "/participants").then().statusCode(200).body("size()", is(1));

        // live: teacher starts, student listens on the event channel, teacher speaks (browser STT text)
        teacher().body(Map.of("state", "ACTIVE")).patch("/api/sessions/" + id + "/state")
                .then().statusCode(200).body("status", is("ACTIVE")).body("startedAt", notNullValue());
        String teacherToken = teacher().get("/api/sessions/" + id + "/ws-token").then().statusCode(200)
                .extract().path("teacherToken");

        List<String> studentEvents = new CopyOnWriteArrayList<>();
        WebSocket student = connect("/ws/sessions/" + id + "/student?token=" + studentToken);
        student.textMessageHandler(studentEvents::add);
        WebSocket teacherText = connect("/ws/sessions/" + id + "/teacher-text?token=" + teacherToken);

        teacherText.writeTextMessage("{\"utteranceId\":\"u1\",\"text\":\"Il machine\",\"isFinal\":false}");
        teacherText.writeTextMessage("{\"utteranceId\":\"u1\",\"text\":\"Il machine learning è una branca dell'intelligenza artificiale.\",\"isFinal\":true}");

        waitFor(() -> studentEvents.stream().anyMatch(e -> e.contains("TRANSCRIPT_FINAL")), 10_000);
        assertTrue(studentEvents.stream().anyMatch(e -> e.contains("TRANSCRIPT_PARTIAL")), "partial broadcast");

        // the partial and the final are ONE segment (final replaces partial)
        waitFor(() -> {
            List<Map<String, Object>> segs = teacher().get("/api/sessions/" + id + "/transcript")
                    .then().statusCode(200).extract().jsonPath().getList("$");
            return segs.size() == 1 && Boolean.TRUE.equals(segs.get(0).get("isFinal"));
        }, 10_000);

        // a socket without a valid token is refused
        WebSocket intruder = connect("/ws/sessions/" + id + "/teacher-text?token=nope");
        waitFor(intruder::isClosed, 5_000);

        // pause: text is not processed
        teacher().body(Map.of("state", "PAUSED")).patch("/api/sessions/" + id + "/state").then().statusCode(200);
        teacherText.writeTextMessage("{\"utteranceId\":\"u2\",\"text\":\"ignored while paused\",\"isFinal\":true}");
        Thread.sleep(500);
        teacher().body(Map.of("state", "ACTIVE")).patch("/api/sessions/" + id + "/state").then().statusCode(200);
        teacherText.writeTextMessage("{\"utteranceId\":\"u3\",\"text\":\"Le reti neurali.\",\"isFinal\":true}");
        waitFor(() -> teacher().get("/api/sessions/" + id + "/transcript").then().extract()
                .jsonPath().getList("$").size() == 2, 10_000);

        // end
        teacher().body(Map.of("state", "ENDED")).patch("/api/sessions/" + id + "/state")
                .then().statusCode(200).body("status", is("ENDED"));
        waitFor(() -> studentEvents.stream().anyMatch(e -> e.contains("\"ENDED\"")), 5_000);
        student.close();
        teacherText.close();

        // transcript export (teacher) and student download (allowed for this session)
        String txt = teacher().get("/api/sessions/" + id + "/transcript?format=txt").then().statusCode(200)
                .header("Content-Disposition", containsString(".txt")).extract().asString();
        assertTrue(txt.contains("intelligenza artificiale"));
        assertFalse(txt.contains("ignored while paused"));
        String srt = teacher().get("/api/sessions/" + id + "/transcript?format=srt").then().statusCode(200)
                .extract().asString();
        assertTrue(srt.contains("-->"));
        given().header("X-Participant-Token", studentToken).get("/api/sessions/" + id + "/transcript")
                .then().statusCode(200);
        given().get("/api/sessions/" + id + "/transcript").then().statusCode(403);

        // ended sessions refuse new participants
        given().contentType(ContentType.JSON)
                .body(Map.of("targetLanguage", "EN", "consentAccepted", true))
                .post("/api/sessions/" + id + "/participants").then().statusCode(403);
    }

    @Test
    void adminEndpoints() {
        as("teacher-1", "teacher").get("/api/ai-providers").then().statusCode(403);
        as("boss", "superadmin").get("/api/ai-providers").then().statusCode(200)
                .body("providerCode", hasItems("GOOGLE_FREE", "MYMEMORY_FREE", "GOOGLE_FREE_TTS"));

        String providerId = as("boss", "superadmin").get("/api/ai-providers").then().extract().jsonPath()
                .getString("find { it.providerCode == 'MYMEMORY_FREE' }.id");
        as("boss", "superadmin").body(Map.of("priority", 15)).patch("/api/ai-providers/" + providerId)
                .then().statusCode(200).body("priority", is(15)).body("providerCode", is("MYMEMORY_FREE"))
                .body("enabled", is(true));

        as("boss", "superadmin").get("/api/admin/settings").then().statusCode(200)
                .body("enabledTargetLanguages", hasItems("IT", "EN", "SQ"));
        as("boss", "superadmin").body(Map.of("maxParticipantsPerSession", 250)).patch("/api/admin/settings")
                .then().statusCode(200).body("maxParticipantsPerSession", is(250));
        as("boss", "superadmin").get("/api/admin/usage?days=7").then().statusCode(200)
                .body("daily.size()", greaterThanOrEqualTo(7));
        as("boss", "superadmin").get("/api/admin/live-sessions").then().statusCode(200);
        as("boss", "superadmin").body(Map.of("maxParticipantsPerSession", 300)).patch("/api/admin/settings")
                .then().statusCode(200);
    }

    // ---------------------------------------------------------------

    private WebSocket connect(String pathAndQuery) throws Exception {
        WebSocketConnectOptions options = new WebSocketConnectOptions()
                .setHost(baseUri.getHost()).setPort(baseUri.getPort()).setURI(pathAndQuery);
        return vertx.createWebSocketClient().connect(options).toCompletionStage().toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
    }

    private static void waitFor(java.util.function.BooleanSupplier condition, long timeoutMs) throws InterruptedException {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(100);
        }
        fail("Condition not met within " + timeoutMs + " ms");
    }
}
