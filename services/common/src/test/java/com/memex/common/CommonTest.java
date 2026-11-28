package com.memex.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.memex.common.analytics.AnalyticsClient;
import com.memex.common.security.AccessTokenVerifier;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CommonTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789abcdef";

    private String token(String type, long ttlMs) {
        return Jwts.builder().subject("u1").claim("email", "a@b.c").claim("role", "ADMIN").claim("type", type)
                .expiration(new Date(System.currentTimeMillis() + ttlMs))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    @Test
    void verifierAcceptsValidAccessToken() {
        var p = new AccessTokenVerifier(SECRET).verify(token("access", 60_000)).orElseThrow();
        assertEquals("u1", p.userId());
        assertEquals("ADMIN", p.role());
    }

    @Test
    void verifierRejectsRefreshExpiredAndForeignTokens() {
        var v = new AccessTokenVerifier(SECRET);
        assertTrue(v.verify(token("refresh", 60_000)).isEmpty());
        assertTrue(v.verify(token("access", -60_000)).isEmpty());
        assertTrue(new AccessTokenVerifier("another-secret-0123456789abcdef0123456789abcdef")
                .verify(token("access", 60_000)).isEmpty());
        assertTrue(v.verify("garbage").isEmpty());
    }

    @Test
    void analyticsClientIsDisabledWithoutUrl() {
        var client = new AnalyticsClient("", "t", "svc");
        assertFalse(client.enabled());
        client.emit("X", null, Map.of()); // must not throw
    }
}
