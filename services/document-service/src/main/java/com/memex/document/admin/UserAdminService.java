package com.memex.document.admin;

import com.memex.document.auth.RefreshTokenRepository;
import com.memex.document.auth.Role;
import com.memex.document.auth.User;
import com.memex.document.auth.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Admin operations on accounts. document-service owns identity, so the rules
 * live here: the last active ADMIN can never be demoted or disabled, an admin
 * cannot lock themselves out, and every change is written to the audit log in
 * the same transaction.
 */
@Service
public class UserAdminService {

    /** Who is acting, as vouched for by user-management-service (which verified the JWT). */
    public record Actor(String id, String email) {}

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final AuditRepository audit;

    public UserAdminService(UserRepository users, RefreshTokenRepository refreshTokens, AuditRepository audit) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<User> list() {
        return users.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user not found"));
    }

    @Transactional
    public User changeRole(Actor actor, UUID id, Role newRole) {
        User target = get(id);
        Role old = target.getRole();
        if (old == newRole) return target;
        if (old == Role.ADMIN) guardLastAdmin(target, "demote");
        target.setRole(newRole);
        users.save(target);
        // Existing refresh tokens would re-issue the old role; force a fresh sign-in.
        refreshTokens.deleteByUserId(target.getId());
        record(actor, "ROLE_CHANGED", target, old + " -> " + newRole);
        return target;
    }

    @Transactional
    public User setDisabled(Actor actor, UUID id, boolean disabled) {
        User target = get(id);
        if (target.isDisabled() == disabled) return target;
        if (disabled) {
            if (target.getId().toString().equals(actor.id())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "you cannot disable your own account");
            }
            if (target.getRole() == Role.ADMIN) guardLastAdmin(target, "disable");
        }
        target.setDisabled(disabled);
        users.save(target);
        if (disabled) refreshTokens.deleteByUserId(target.getId());
        record(actor, disabled ? "USER_DISABLED" : "USER_ENABLED", target, null);
        return target;
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> recentAudit(int limit) {
        return audit.findAllByOrderByIdDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 200))));
    }

    private void guardLastAdmin(User target, String verb) {
        long activeAdmins = users.countByRoleAndDisabledFalse(Role.ADMIN);
        boolean targetIsActiveAdmin = target.getRole() == Role.ADMIN && !target.isDisabled();
        if (targetIsActiveAdmin && activeAdmins <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "cannot " + verb + " the last active admin");
        }
    }

    private void record(Actor actor, String action, User target, String detail) {
        audit.save(new AuditEntry(actor.id(), actor.email(), action,
                target.getId().toString(), target.getEmail(), detail));
    }
}
