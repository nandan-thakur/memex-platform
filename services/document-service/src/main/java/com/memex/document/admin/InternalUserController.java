package com.memex.document.admin;

import com.memex.document.auth.Role;
import com.memex.document.auth.User;
import com.memex.document.docs.DocumentRepository;
import com.memex.document.docs.SpaceRepository;
import com.memex.document.auth.UserRepository;
import com.memex.document.admin.UserAdminService.Actor;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Identity admin API for user-management-service and admin-dashboard-service.
 * Authenticated with the shared internal token; the acting admin is passed in
 * X-Actor-* headers by the calling service, which has already verified the
 * admin's JWT. Users never reach these endpoints directly.
 */
@RestController
@RequestMapping("/internal")
public class InternalUserController {

    public record UserView(UUID id, String email, String displayName, Role role, boolean disabled,
                           Instant createdAt, Instant lastLoginAt) {
        static UserView of(User u) {
            return new UserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.isDisabled(),
                    u.getCreatedAt(), u.getLastLoginAt());
        }
    }

    public record RolePayload(Role role) {}

    public record DisabledPayload(boolean disabled) {}

    public record AuditView(long id, String actorEmail, String action, String targetEmail, String detail,
                            Instant createdAt) {}

    public record DayCount(LocalDate day, long count) {}

    public record AuthorStat(String name, long documents) {}

    public record StatsView(long users, Map<Role, Long> usersByRole, long disabledUsers, long documents,
                            long spaces, List<DayCount> signupsByDay, List<DayCount> documentsByDay,
                            List<AuthorStat> topAuthors) {}

    private final UserAdminService admin;
    private final UserRepository users;
    private final DocumentRepository documents;
    private final SpaceRepository spaces;
    private final String internalToken;

    public InternalUserController(UserAdminService admin, UserRepository users, DocumentRepository documents,
                                  SpaceRepository spaces, @Value("${memex.internal.token}") String internalToken) {
        this.admin = admin;
        this.users = users;
        this.documents = documents;
        this.spaces = spaces;
        this.internalToken = internalToken;
    }

    @GetMapping("/users")
    public List<UserView> list(@RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return admin.list().stream().map(UserView::of).toList();
    }

    @GetMapping("/users/{id}")
    public UserView get(@PathVariable UUID id, @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return UserView.of(admin.get(id));
    }

    @PatchMapping("/users/{id}/role")
    public UserView changeRole(@PathVariable UUID id, @RequestBody RolePayload body,
                               @RequestHeader("X-Internal-Token") String token,
                               @RequestHeader("X-Actor-Id") String actorId,
                               @RequestHeader("X-Actor-Email") String actorEmail) {
        requireToken(token);
        if (body.role() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "role required");
        return UserView.of(admin.changeRole(new Actor(actorId, actorEmail), id, body.role()));
    }

    @PatchMapping("/users/{id}/disabled")
    public UserView setDisabled(@PathVariable UUID id, @RequestBody DisabledPayload body,
                                @RequestHeader("X-Internal-Token") String token,
                                @RequestHeader("X-Actor-Id") String actorId,
                                @RequestHeader("X-Actor-Email") String actorEmail) {
        requireToken(token);
        return UserView.of(admin.setDisabled(new Actor(actorId, actorEmail), id, body.disabled()));
    }

    @GetMapping("/audit")
    public List<AuditView> audit(@RequestParam(defaultValue = "50") int limit,
                                 @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return admin.recentAudit(limit).stream()
                .map(a -> new AuditView(a.getId(), a.getActorEmail(), a.getAction(), a.getTargetEmail(),
                        a.getDetail(), a.getCreatedAt()))
                .toList();
    }

    /** Live identity + content figures for the dashboard (last 30 days of daily series). */
    @GetMapping("/stats")
    public StatsView stats(@RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        Instant since = Instant.now().minus(29, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS);
        Map<Role, Long> byRole = new EnumMap<>(Role.class);
        for (Role r : Role.values()) byRole.put(r, users.countByRole(r));
        List<Instant> signups = users.findAll().stream().map(User::getCreatedAt)
                .filter(t -> !t.isBefore(since)).toList();
        List<AuthorStat> top = documents.topAuthors(PageRequest.of(0, 5)).stream()
                .map(a -> new AuthorStat(a.getName(), a.getTotal())).toList();
        return new StatsView(users.count(), byRole, users.countByDisabledTrue(), documents.count(), spaces.count(),
                series(since, signups), series(since, documents.createdSince(since)), top);
    }

    /** Dense daily series: days with no activity are present with count 0. */
    static List<DayCount> series(Instant since, List<Instant> stamps) {
        Map<LocalDate, Long> counts = new TreeMap<>();
        LocalDate start = since.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate end = LocalDate.now(ZoneOffset.UTC);
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) counts.put(d, 0L);
        for (Instant t : stamps) counts.merge(t.atZone(ZoneOffset.UTC).toLocalDate(), 1L, Long::sum);
        List<DayCount> out = new ArrayList<>();
        counts.forEach((d, c) -> out.add(new DayCount(d, c)));
        return out;
    }

    private void requireToken(String token) {
        if (!internalToken.equals(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "bad internal token");
        }
    }
}
