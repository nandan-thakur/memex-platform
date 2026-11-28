package com.memex.document.auth;

import com.memex.document.auth.JwtService.AccessToken;
import com.memex.document.auth.JwtService.RefreshTokenPair;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.memex.common.analytics.AnalyticsClient;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AuthController {

    static final String REFRESH_COOKIE = "memex_refresh";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final long refreshTtlDays;
    private final AnalyticsClient analytics;

    public AuthController(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            @Value("${memex.jwt.refresh-ttl-days}") long refreshTtlDays,
            AnalyticsClient analytics) {
        this.analytics = analytics;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTtlDays = refreshTtlDays;
    }

    public record SignupRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 80) String displayName,
            @NotBlank @Size(min = 8, max = 128) String password) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record AuthResponse(String accessToken, Instant accessTokenExpiresAt, Map<String, Object> user) {}

    @PostMapping("/auth/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request, HttpServletResponse response) {
        String email = request.email().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "email already registered");
        }
        // First user becomes ADMIN so the instance can be managed; everyone after is an EDITOR.
        Role role = users.count() == 0 ? Role.ADMIN : Role.EDITOR;
        User user = users.save(new User(email, request.displayName(), passwordEncoder.encode(request.password()), role));
        analytics.emit("SIGNUP", user.getId().toString(), Map.of("role", role.name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(issueTokens(user, response));
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        User user = users.findByEmail(request.email().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid credentials"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid credentials");
        }
        requireEnabled(user);
        user.markLogin();
        users.save(user);
        analytics.emit("LOGIN", user.getId().toString(), Map.of());
        return issueTokens(user, response);
    }

    /** Rotates the refresh token: the old one is revoked, a new pair is issued. */
    @PostMapping("/auth/refresh")
    public AuthResponse refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        if (refreshToken == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "no refresh token");
        }
        Claims claims;
        try {
            claims = jwtService.parse(refreshToken, "refresh");
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid refresh token");
        }
        UUID jti = UUID.fromString(claims.getId());
        RefreshToken stored = refreshTokens.findById(jti)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "unknown refresh token"));
        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())
                || !stored.getTokenHash().equals(JwtService.sha256(refreshToken))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "refresh token no longer valid");
        }
        stored.revoke();
        refreshTokens.save(stored);
        User user = users.findById(stored.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user gone"));
        requireEnabled(user);
        return issueTokens(user, response);
    }

    @PostMapping("/auth/logout")
    public Map<String, String> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        if (refreshToken != null) {
            try {
                Claims claims = jwtService.parse(refreshToken, "refresh");
                refreshTokens.findById(UUID.fromString(claims.getId())).ifPresent(t -> {
                    t.revoke();
                    refreshTokens.save(t);
                });
            } catch (IllegalArgumentException ignored) {
                // Already unusable; still clear the cookie below.
            }
        }
        clearRefreshCookie(response);
        return Map.of("status", "logged out");
    }

    @GetMapping("/api/me")
    public Map<String, Object> me(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user gone"));
        return userPayload(user);
    }

    /** RBAC smoke endpoint: admins only. */
    @GetMapping("/api/admin/ping")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> adminPing() {
        return Map.of("status", "admin ok");
    }

    private static void requireEnabled(User user) {
        if (user.isDisabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "account disabled");
        }
    }

    private AuthResponse issueTokens(User user, HttpServletResponse response) {
        AccessToken access = jwtService.createAccessToken(user);
        RefreshTokenPair refresh = jwtService.createRefreshToken(user);
        refreshTokens.save(new RefreshToken(
                refresh.jti(), user.getId(), JwtService.sha256(refresh.token()), refresh.expiresAt()));
        setRefreshCookie(response, refresh.token(), (int) (refreshTtlDays * 24 * 60 * 60));
        return new AuthResponse(access.token(), access.expiresAt(), userPayload(user));
    }

    private Map<String, Object> userPayload(User user) {
        return Map.of(
                "id", user.getId().toString(),
                "email", user.getEmail(),
                "displayName", user.getDisplayName(),
                "role", user.getRole().name());
    }

    /**
     * Refresh token lives in an httpOnly cookie so JavaScript (and any XSS payload)
     * can never read it; SameSite=Strict keeps browsers from sending it cross-site,
     * which is what lets us run cookie auth without CSRF tokens. The access token
     * stays in memory only and expires in minutes.
     */
    private void setRefreshCookie(HttpServletResponse response, String token, int maxAgeSeconds) {
        Cookie cookie = new Cookie(REFRESH_COOKIE, token);
        cookie.setHttpOnly(true);
        cookie.setPath("/auth");
        cookie.setMaxAge(maxAgeSeconds);
        cookie.setAttribute("SameSite", "Strict");
        response.addCookie(cookie);
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(REFRESH_COOKIE, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/auth");
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Strict");
        response.addCookie(cookie);
    }
}
