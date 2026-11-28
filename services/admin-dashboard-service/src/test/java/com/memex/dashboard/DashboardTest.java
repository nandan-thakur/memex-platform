package com.memex.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.memex.dashboard.events.EventStore;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:dashboard-test;DB_CLOSE_DELAY=-1",
        "memex.jwt.secret=unit-test-secret-0123456789abcdef0123456789abcdef",
        "memex.internal.token=test-internal",
        "memex.poller.enabled=false"
})
class DashboardTest {

    static HttpServer identityStub;
    final HttpClient http = HttpClient.newHttpClient();

    @Autowired EventStore store;
    @Value("${local.server.port}") int port;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) throws Exception {
        identityStub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        identityStub.createContext("/internal/stats", ex -> {
            byte[] body = "{\"users\":3,\"documents\":7}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        identityStub.start();
        registry.add("memex.document-service.url", () -> "http://127.0.0.1:" + identityStub.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        identityStub.stop(0);
    }

    private String adminToken(String role) {
        return Jwts.builder().subject("u1").claim("email", "a@b.c").claim("role", role).claim("type", "access")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor("unit-test-secret-0123456789abcdef0123456789abcdef"
                        .getBytes(StandardCharsets.UTF_8))).compact();
    }

    private HttpResponse<String> call(String method, String path, Map<String, String> headers, String body) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        headers.forEach(b::header);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void ingestRequiresInternalTokenAndKnownType() throws Exception {
        var json = Map.of("Content-Type", "application/json");
        assertEquals(403, call("POST", "/internal/events",
                Map.of("Content-Type", "application/json", "X-Internal-Token", "wrong"), "{\"type\":\"LOGIN\"}").statusCode());
        var ok = Map.of("Content-Type", "application/json", "X-Internal-Token", "test-internal");
        assertEquals(400, call("POST", "/internal/events", ok, "{\"type\":\"NOPE\"}").statusCode());
        assertEquals(202, call("POST", "/internal/events", ok,
                "{\"type\":\"SEARCH\",\"source\":\"search-service\",\"userId\":\"u1\",\"props\":{\"q\":\"x\"}}").statusCode());
    }

    @Test
    void overviewAggregatesEventsAndIdentityStats() throws Exception {
        store.insert("LOGIN", "document-service", "u-a", null, Map.of(), Instant.now());
        store.insert("LOGIN", "document-service", "u-a", null, Map.of(), Instant.now());
        store.insert("LOGIN", "document-service", "u-b", null, Map.of(), Instant.now());
        store.insert("DOC_UPSERT", "document-service", null, "d1", Map.of(), Instant.now());
        var res = call("GET", "/api/admin/dashboard/overview?days=7",
                Map.of("Authorization", "Bearer " + adminToken("ADMIN")), null);
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"LOGIN\":3"), res.body());
        assertTrue(res.body().contains("\"DOC_UPSERT\":1"), res.body());
        assertTrue(res.body().contains("\"users\":3"), res.body());
        assertTrue(res.body().contains("\"count\":2"), "two distinct users logged in today: " + res.body());
    }

    @Test
    void overviewIsAdminOnly() throws Exception {
        assertEquals(403, call("GET", "/api/admin/dashboard/overview",
                Map.of("Authorization", "Bearer " + adminToken("EDITOR")), null).statusCode());
        assertEquals(403, call("GET", "/api/admin/dashboard/overview", Map.of(), null).statusCode());
    }

    @Test
    void outboxCursorRoundTrips() {
        assertEquals(0, store.cursor("unit"));
        store.saveCursor("unit", 5);
        store.saveCursor("unit", 9);
        assertEquals(9, store.cursor("unit"));
    }
}
