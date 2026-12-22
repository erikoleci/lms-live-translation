package com.tili.livetranslation;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/** superadmin → admin → teacher: who can sign in, what each role can create and what it can see. */
@QuarkusTest
class AccountFlowTest {

    private static final String ROOT = "root@zana.test";
    private static final String NEW_PASSWORD = "Nje-fjalekalim-i-ri";

    private static RequestSpecification json() {
        return given().contentType(ContentType.JSON);
    }

    private static RequestSpecification as(String token) {
        return json().header("Authorization", "Bearer " + token);
    }

    private static ExtractableResponse<Response> login(String email, String password) {
        return json().body(Map.of("email", email, "password", password)).post("/api/auth/login").then().extract();
    }

    /** First login with the one-time password, then the forced change. Returns a working token. */
    private static String activate(String email, String temporary) {
        var first = login(email, temporary);
        if (first.statusCode() != 200) return login(email, NEW_PASSWORD).path("token"); // already activated
        String pending = first.path("token");
        as(pending).get("/api/sessions").then().statusCode(403); // nothing works before the change
        return as(pending).body(Map.of("currentPassword", temporary, "newPassword", NEW_PASSWORD))
                .post("/api/auth/change-password").then().statusCode(200)
                .body("user.mustChangePassword", is(false)).extract().path("token");
    }

    private static String email(String name) {
        return name + "-" + UUID.randomUUID().toString().substring(0, 8) + "@zana.test";
    }

    private static ExtractableResponse<Response> create(String token, String email, String institution) {
        return as(token).body(Map.of("email", email, "fullName", "Test " + email, "institution", institution))
                .post("/api/users").then().statusCode(201).body("temporaryPassword", notNullValue()).extract();
    }

    @Test
    void rolesAndVisibility() {
        String root = activate(ROOT, "Bootstrap-Pass-1");
        as(root).get("/api/auth/me").then().statusCode(200).body("role", is("SUPERADMIN"));
        as(root).get("/api/ai-providers").then().statusCode(200);

        // two institutions, one teacher each
        String adminMail = email("admin-a");
        var adminA = create(root, adminMail.toUpperCase(), "Universiteti A");
        String adminToken = activate(adminMail, adminA.path("temporaryPassword"));
        String adminBMail = email("admin-b");
        String adminBToken = activate(adminBMail, create(root, adminBMail, "Universiteti B").path("temporaryPassword"));

        String teacherMail = email("teacher-a");
        var teacher = create(adminToken, teacherMail, "ignored");
        String teacherId = teacher.path("user.id");
        String teacherToken = activate(teacherMail, teacher.path("temporaryPassword"));
        as(teacherToken).get("/api/auth/me").then().body("role", is("TEACHER")).body("institution", is("Universiteti A"));

        // nobody can go above their role
        as(teacherToken).get("/api/users").then().statusCode(403);
        as(teacherToken).get("/api/admin/usage").then().statusCode(403);
        as(adminToken).get("/api/ai-providers").then().statusCode(403);
        as(adminToken).get("/api/admin/settings").then().statusCode(403);
        json().get("/api/users").then().statusCode(401);
        as(teacherToken + "x").get("/api/auth/me").then().statusCode(401);

        // sessions: own admin and superadmin see them, the other institution doesn't
        String sessionId = as(teacherToken).body(Map.of("title", "Leksion", "sourceLanguage", "IT", "targetLanguages", List.of("SQ")))
                .post("/api/sessions").then().statusCode(201).body("teacherId", is(teacherId)).extract().path("id");
        as(adminToken).get("/api/sessions").then().statusCode(200).body("id", hasItem(sessionId));
        as(adminToken).get("/api/sessions/" + sessionId).then().statusCode(200);
        as(adminToken).get("/api/admin/live-sessions").then().statusCode(200).body("id", hasItem(sessionId));
        as(adminToken).get("/api/admin/usage?days=7").then().statusCode(200)
                .body("sessions", is(1)).body("byProvider.size()", is(0)).body("$", not(hasKey("estimatedCostCents")));
        as(root).get("/api/sessions").then().body("id", hasItem(sessionId));
        as(adminBToken).get("/api/sessions").then().statusCode(200).body("id", not(hasItem(sessionId)));
        as(adminBToken).get("/api/sessions/" + sessionId).then().statusCode(403);
        as(adminBToken).get("/api/admin/live-sessions").then().body("id", not(hasItem(sessionId)));
        as(adminBToken).get("/api/admin/usage?days=7").then().body("sessions", is(0));

        // accounts: same isolation
        as(adminToken).get("/api/users").then().body("size()", is(1)).body("[0].sessionCount", is(1));
        as(adminBToken).get("/api/users").then().body("size()", is(0));
        as(adminBToken).post("/api/users/" + teacherId + "/reset-password").then().statusCode(404);
        as(adminToken).delete("/api/users/" + adminA.path("user.id")).then().statusCode(404);
        as(root).get("/api/users").then().body("find { it.email == '" + adminMail + "' }.teacherCount", is(1))
                .body("role", not(hasItem("SUPERADMIN")));
        as(adminToken).delete("/api/users/" + teacherId).then().statusCode(409); // has sessions
        as(root).delete("/api/users/" + adminA.path("user.id")).then().statusCode(409); // has teachers
        as(adminToken).body(Map.of("email", teacherMail, "fullName", "Dublikat")).post("/api/users").then().statusCode(409);
        as(adminToken).body(Map.of("email", "jo-email", "fullName", "X")).post("/api/users").then().statusCode(400);

        // disabling the admin locks its teachers out at once; enabling brings them back
        as(root).body(Map.of("active", false)).patch("/api/users/" + adminA.path("user.id")).then().statusCode(200);
        as(teacherToken).get("/api/sessions").then().statusCode(401);
        json().body(Map.of("email", teacherMail, "password", NEW_PASSWORD)).post("/api/auth/login").then().statusCode(403);
        as(root).body(Map.of("active", true)).patch("/api/users/" + adminA.path("user.id")).then().statusCode(200);
        as(teacherToken).get("/api/sessions").then().statusCode(200);

        // a reset invalidates the old token and password
        String again = as(adminToken).post("/api/users/" + teacherId + "/reset-password").then().statusCode(200)
                .extract().path("temporaryPassword");
        as(teacherToken).get("/api/sessions").then().statusCode(401);
        json().body(Map.of("email", teacherMail, "password", NEW_PASSWORD)).post("/api/auth/login").then().statusCode(401);
        json().body(Map.of("email", teacherMail, "password", again)).post("/api/auth/login").then().statusCode(200);
    }

    @Test
    void demoAccountsWorkWithoutPasswordChange() {
        String admin = login("demo-admin@zana.test", "Demo-A1").path("token");
        as(admin).get("/api/users").then().statusCode(200).body("email", hasItem("demo-teacher@zana.test"));
        String teacher = login("Demo-Teacher@zana.test", "Demo-T1").path("token");
        as(teacher).get("/api/sessions").then().statusCode(200);
    }

    @Test
    void guessingIsSlowedDown() {
        String mail = email("nobody");
        for (int i = 0; i < 8; i++) {
            json().body(Map.of("email", mail, "password", "wrong-" + i)).post("/api/auth/login").then().statusCode(401);
        }
        json().body(Map.of("email", mail, "password", "wrong")).post("/api/auth/login").then().statusCode(429);
    }
}
