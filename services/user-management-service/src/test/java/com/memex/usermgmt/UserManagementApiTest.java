package com.memex.usermgmt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Real HTTP against the service, with a stub standing in for document-service. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "memex.jwt.secret=unit-test-secret-0123456789abcdef0123456789abcdef",
        "memex.internal.token=test-internal"
})
class UserManagementApiTest {

    static HttpServer stub;
    static final List<String> upstreamCalls = new CopyOnWriteArrayList<>();
    final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}") int port;

    @BeforeAll
    static void startStub() throws Exception {
        stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/internal/users", ex -> {
            upstreamCalls.add(ex.getRequestMethod() + " " + ex.getRequestURI() + " token="
                    + ex.getRequestHeaders().getFirst("X-Internal-Token")
                    + " actor=" + ex.getRequestHeaders().getFirst("X-Actor-Email"));
            boolean demote = ex.getRequestURI().getPath().endsWith("/role");
            byte[] body = (demote ? "{\"message\":\"cannot demote the last active admin\"}" : "[{\"email\":\"a@b.c\"}]")
                    .getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(demote ? 409 : 200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        stub.start();
    }

    @AfterAll
    static void stopStub() {
        stub.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) throws Exception {
        if (stub == null) startStub();
        registry.add("memex.document-service.url", () -> "http://127.0.0.1:" + stub.getAddress().getPort());
    }

    private String token(String role) {
        return Jwts.builder().subject("11111111-1111-1111-1111-111111111111").claim("email", "boss@memex.test")
                .claim("role", role).claim("type", "access").expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor("unit-test-secret-0123456789abcdef0123456789abcdef"
                        .getBytes(StandardCharsets.UTF_8))).compact();
    }

    private HttpResponse<String> send(String method, String path, String bearer, String json) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        if (json != null) b.header("Content-Type", "application/json");
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void requiresAdminRole() throws Exception {
        assertEquals(403, send("GET", "/api/admin/users", null, null).statusCode());
        assertEquals(403, send("GET", "/api/admin/users", token("EDITOR"), null).statusCode());
    }

    @Test
    void adminListsUsersThroughInternalToken() throws Exception {
        var res = send("GET", "/api/admin/users", token("ADMIN"), null);
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("a@b.c"));
        assertTrue(upstreamCalls.stream().anyMatch(c -> c.contains("token=test-internal")));
    }

    @Test
    void upstreamConflictIsRelayedWithItsMessageAndActor() throws Exception {
        var res = send("PATCH", "/api/admin/users/22222222-2222-2222-2222-222222222222/role", token("ADMIN"),
                "{\"role\":\"EDITOR\"}");
        assertEquals(409, res.statusCode());
        assertTrue(res.body().contains("last active admin"), res.body());
        assertTrue(upstreamCalls.stream().anyMatch(c -> c.contains("actor=boss@memex.test")), upstreamCalls.toString());
    }

    @Test
    void invalidRoleIsRejectedLocally() throws Exception {
        var res = send("PATCH", "/api/admin/users/22222222-2222-2222-2222-222222222222/role", token("ADMIN"),
                "{\"role\":\"GOD\"}");
        assertEquals(400, res.statusCode());
    }
}
