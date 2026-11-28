package com.memex.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javax.crypto.SecretKey;

/**
 * Verifies the HS256 access tokens document-service issues (same shared secret).
 * New services use this instead of copying JwtService; it only verifies, never issues.
 */
public class AccessTokenVerifier {

    public record Principal(String userId, String email, String role) {}

    private final SecretKey key;

    public AccessTokenVerifier(String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** Returns the principal for a valid, unexpired access token, or empty. */
    public Optional<Principal> verify(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!"access".equals(claims.get("type", String.class))) return Optional.empty();
            return Optional.of(new Principal(
                    claims.getSubject(), claims.get("email", String.class), claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
