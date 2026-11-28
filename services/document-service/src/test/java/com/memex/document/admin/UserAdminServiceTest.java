package com.memex.document.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.memex.document.admin.UserAdminService.Actor;
import com.memex.document.auth.Role;
import com.memex.document.auth.User;
import com.memex.document.auth.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:user-admin-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UserAdminServiceTest {

    @Autowired UserAdminService service;
    @Autowired UserRepository users;
    @Autowired AuditRepository audit;

    private User admin;
    private User admin2;
    private User editor;
    private Actor actor;

    @BeforeEach
    void setUp() {
        audit.deleteAll();
        users.deleteAll();
        admin = users.save(new User("admin@memex.test", "Admin", "x", Role.ADMIN));
        editor = users.save(new User("editor@memex.test", "Editor", "x", Role.EDITOR));
        actor = new Actor(admin.getId().toString(), admin.getEmail());
    }

    @Test
    void cannotDemoteOrDisableTheLastAdmin() {
        var demote = assertThrows(ResponseStatusException.class,
                () -> service.changeRole(actor, admin.getId(), Role.EDITOR));
        assertEquals(HttpStatus.CONFLICT, demote.getStatusCode());
        var other = new Actor(editor.getId().toString(), editor.getEmail());
        var disable = assertThrows(ResponseStatusException.class,
                () -> service.setDisabled(other, admin.getId(), true));
        assertEquals(HttpStatus.CONFLICT, disable.getStatusCode());
        assertEquals(0, audit.count());
    }

    @Test
    void canDemoteAnAdminWhenAnotherActiveAdminExists() {
        admin2 = users.save(new User("admin2@memex.test", "Admin2", "x", Role.ADMIN));
        service.changeRole(actor, admin2.getId(), Role.VIEWER);
        assertEquals(Role.VIEWER, users.findById(admin2.getId()).orElseThrow().getRole());
        assertEquals("ROLE_CHANGED", audit.findAll().get(0).getAction());
    }

    @Test
    void disabledAdminDoesNotCountAsActive() {
        admin2 = users.save(new User("admin2@memex.test", "Admin2", "x", Role.ADMIN));
        service.setDisabled(actor, admin2.getId(), true);
        // admin is now the only active admin again
        assertThrows(ResponseStatusException.class, () -> service.changeRole(actor, admin.getId(), Role.EDITOR));
    }

    @Test
    void adminCannotDisableSelf() {
        admin2 = users.save(new User("admin2@memex.test", "Admin2", "x", Role.ADMIN));
        assertThrows(ResponseStatusException.class, () -> service.setDisabled(actor, admin.getId(), true));
    }

    @Test
    void disableAndEnableAreAudited() {
        service.setDisabled(actor, editor.getId(), true);
        assertTrue(users.findById(editor.getId()).orElseThrow().isDisabled());
        service.setDisabled(actor, editor.getId(), false);
        assertFalse(users.findById(editor.getId()).orElseThrow().isDisabled());
        var log = service.recentAudit(10);
        assertEquals(2, log.size());
        assertEquals("USER_ENABLED", log.get(0).getAction());
        assertEquals("USER_DISABLED", log.get(1).getAction());
        assertEquals(editor.getEmail(), log.get(0).getTargetEmail());
    }
}
