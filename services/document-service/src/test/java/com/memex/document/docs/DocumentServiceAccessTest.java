package com.memex.document.docs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.memex.document.auth.Role;
import com.memex.document.auth.User;
import com.memex.document.auth.UserRepository;
import com.memex.document.outbox.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:docservice-access-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class DocumentServiceAccessTest {

    @Autowired DocumentService service;
    @Autowired UserRepository users;
    @Autowired DocumentRepository documents;
    @Autowired OutboxEventRepository outbox;

    private User viewer;
    private User editor;
    private User otherEditor;
    private User admin;

    @BeforeEach
    void setUp() {
        outbox.deleteAll();
        documents.deleteAll();
        users.deleteAll();
        viewer = users.save(new User("viewer@memex.test", "Viewer", "x", Role.VIEWER));
        editor = users.save(new User("editor@memex.test", "Editor", "x", Role.EDITOR));
        otherEditor = users.save(new User("other@memex.test", "Other", "x", Role.EDITOR));
        admin = users.save(new User("admin@memex.test", "Admin", "x", Role.ADMIN));
    }

    @Test
    void viewerCannotCreate() {
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.create(viewer, "T", "{}", "text", null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void viewerCannotDelete() {
        Document doc = service.create(editor, "T", "{}", "text", null);
        var ex = assertThrows(ResponseStatusException.class, () -> service.delete(viewer, doc.getId()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void editorCreatesAndUpdatesOwnDocument() {
        Document doc = service.create(editor, "Draft", "{}", "v1", null);
        Document updated = service.update(editor, doc.getId(), doc.getVersion(), "Draft 2", "{}", "v2", null);
        assertEquals("Draft 2", updated.getTitle());
    }

    @Test
    void editorCannotUpdateAnotherEditorsDocument() {
        Document doc = service.create(editor, "Mine", "{}", "v1", null);
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.update(otherEditor, doc.getId(), doc.getVersion(), "Hijack", "{}", "x", null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void editorCannotDeleteAnotherEditorsDocument() {
        Document doc = service.create(editor, "Mine", "{}", "v1", null);
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.delete(otherEditor, doc.getId()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void adminCanUpdateAndDeleteAnyDocument() {
        Document doc = service.create(editor, "Mine", "{}", "v1", null);
        service.update(admin, doc.getId(), doc.getVersion(), "Admin edit", "{}", "v2", null);
        service.delete(admin, doc.getId());
        assertTrue(documents.findById(doc.getId()).isEmpty());
    }

    @Test
    void staleExpectedVersionIsRejectedWithConflict() {
        Document doc = service.create(editor, "T", "{}", "v1", null);
        service.update(editor, doc.getId(), doc.getVersion(), "T2", "{}", "v2", null);
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.update(editor, doc.getId(), doc.getVersion(), "T3", "{}", "v3", null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void writesEmitOutboxEvents() {
        long before = outbox.count();
        Document doc = service.create(editor, "T", "{}", "v1", null);
        service.delete(editor, doc.getId());
        assertEquals(before + 2, outbox.count());
    }

    @Test
    void everyoneCanRead() {
        Document doc = service.create(editor, "Shared", "{}", "v1", null);
        assertEquals("Shared", service.get(doc.getId()).getTitle());
        assertTrue(service.list(null).stream().anyMatch(d -> d.getId().equals(doc.getId())));
    }
}
