package com.memex.usermgmt.users;

import com.memex.common.security.AccessTokenVerifier.Principal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Admin-only REST API for managing users. All rules are enforced by document-service. */
@RestController
@RequestMapping("/api/admin")
public class UserAdminController {

    private static final Set<String> ROLES = Set.of("ADMIN", "EDITOR", "VIEWER");

    public record RolePayload(String role) {}

    public record DisabledPayload(boolean disabled) {}

    private final IdentityClient identity;

    public UserAdminController(IdentityClient identity) {
        this.identity = identity;
    }

    @GetMapping("/users")
    public List<Map<String, Object>> list() {
        return identity.list();
    }

    @PatchMapping("/users/{id}/role")
    public Map<String, Object> changeRole(@PathVariable UUID id, @RequestBody RolePayload body,
                                          @AuthenticationPrincipal Principal actor) {
        if (body.role() == null || !ROLES.contains(body.role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "role must be ADMIN, EDITOR or VIEWER");
        }
        return identity.changeRole(actor, id, body.role());
    }

    @PatchMapping("/users/{id}/disabled")
    public Map<String, Object> setDisabled(@PathVariable UUID id, @RequestBody DisabledPayload body,
                                           @AuthenticationPrincipal Principal actor) {
        return identity.setDisabled(actor, id, body.disabled());
    }

    @GetMapping("/audit")
    public List<Map<String, Object>> audit(@RequestParam(defaultValue = "50") int limit) {
        return identity.audit(limit);
    }
}
