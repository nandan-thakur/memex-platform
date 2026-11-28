package com.memex.document.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessTtlMinutes;
    private final long refreshTtlDays;

    public JwtService(
            @Value("${memex.jwt.secret}") String secret,
            @Value("${memex.jwt.access-ttl-minutes}") long accessTtlMinutes,
            @Value("${memex.jwt.refresh-ttl-days}") long refreshTtlDays) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlMinutes = accessTtlMinutes;
        this.refreshTtlDays = refreshTtlDays;
    }

    public record AccessToken(String token, Instant expiresAt) {}

    public record RefreshTokenPair(UUID jti, String token, Instant expiresAt) {}

    public AccessToken createAccessToken(User user) {
        Instant expiresAt = Instant.now().plus(accessTtlMinutes, ChronoUnit.MINUTES);
        String token = Jwts.builder()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim("type", "access")
                .issuedAt(new java.util.Date())
                .expiration(java.util.Date.from(expiresAt))
                .signWith(key)
                .compact();
        return new AccessToken(token, expiresAt);
    }

    public RefreshTokenPair createRefreshToken(User user) {
        UUID jti = UUID.randomUUID();
        Instant expiresAt = Instant.now().plus(refreshTtlDays, ChronoUnit.DAYS);
        String token = Jwts.builder()
                .subject(user.getId().toString())
                .id(jti.toString())
                .claim("type", "refresh")
                .issuedAt(new java.util.Date())
                .expiration(java.util.Date.from(expiresAt))
                .signWith(key)
                .compact();
        return new RefreshTokenPair(jti, token, expiresAt);
    }

    /** Parses and validates a token, rejecting wrong types, bad signatures and expiry. */
    public Claims parse(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!expectedType.equals(claims.get("type", String.class))) {
                throw new IllegalArgumentException("wrong token type");
            }
            return claims;
        } catch (JwtException e) {
            throw new IllegalArgumentException("invalid token", e);
        }
    }

    public static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
